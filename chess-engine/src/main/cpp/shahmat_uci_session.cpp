#include "shahmat_uci_session.h"

#include <algorithm>
#include <chrono>
#include <cctype>
#include <mutex>
#include <sstream>
#include <vector>

#include "stockfish/bitboard.h"
#include "stockfish/misc.h"
#include "stockfish/position.h"
#include "stockfish/score.h"
#include "stockfish/search.h"
#include "stockfish/tune.h"
#include "stockfish/types.h"
#include "stockfish/uci.h"
#include "stockfish/ucioption.h"

namespace shahmat {

namespace {
std::once_flag g_sfInitFlag;

void ensureStockfishGlobalsInitialized() {
    std::call_once(g_sfInitFlag, []() {
        Stockfish::Bitboards::init();
        Stockfish::Position::init();
    });
}

constexpr auto kStartFEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

Stockfish::Search::LimitsType parseUciLimits(std::istream& is) {
    using namespace Stockfish;
    Search::LimitsType limits;
    std::string token;
    limits.startTime = now();

    while (is >> token) {
        if (token == "searchmoves") {
            while (is >> token) {
                std::transform(token.begin(), token.end(), token.begin(),
                               [](unsigned char c) { return char(std::tolower(c)); });
                limits.searchmoves.push_back(token);
            }
        } else if (token == "wtime") {
            is >> limits.time[WHITE];
        } else if (token == "btime") {
            is >> limits.time[BLACK];
        } else if (token == "winc") {
            is >> limits.inc[WHITE];
        } else if (token == "binc") {
            is >> limits.inc[BLACK];
        } else if (token == "movestogo") {
            is >> limits.movestogo;
        } else if (token == "depth") {
            is >> limits.depth;
        } else if (token == "nodes") {
            is >> limits.nodes;
        } else if (token == "movetime") {
            is >> limits.movetime;
        } else if (token == "mate") {
            is >> limits.mate;
        } else if (token == "perft") {
            is >> limits.perft;
        } else if (token == "infinite") {
            limits.infinite = 1;
        } else if (token == "ponder") {
            limits.ponderMode = true;
        }
    }
    return limits;
}
} // namespace

ShahmatUciSession::ShahmatUciSession(const std::string& nnueDir)
    : nnueDirectory_(nnueDir) {
    ensureStockfishGlobalsInitialized();
    std::string dummyBinaryPath = nnueDirectory_.empty() ? "./stockfish" : (nnueDirectory_ + "/stockfish");
    engine_ = std::make_unique<Stockfish::Engine>(dummyBinaryPath);
    Stockfish::Tune::init(engine_->get_options());

    engine_->get_options().add_info_listener([this](const std::optional<std::string>& str) {
        if (str.has_value() && !str->empty()) {
            std::istringstream iss(*str);
            std::string line;
            while (std::getline(iss, line)) {
                if (!line.empty()) {
                    pushOutput("info string " + line);
                }
            }
        }
    });

    engine_->set_on_iter([this](const Stockfish::Engine::InfoIter& info) {
        std::ostringstream ss;
        ss << "info depth " << info.depth
           << " currmove " << info.currmove
           << " currmovenumber " << info.currmovenumber;
        pushOutput(ss.str());
    });

    engine_->set_on_update_no_moves([this](const Stockfish::Engine::InfoShort& info) {
        std::ostringstream ss;
        ss << "info depth " << info.depth
           << " score " << Stockfish::UCIEngine::format_score(info.score);
        pushOutput(ss.str());
    });

    engine_->set_on_update_full([this](const Stockfish::Engine::InfoFull& info) {
        bool showWDL = engine_->get_options()["UCI_ShowWDL"];
        std::ostringstream ss;
        ss << "info depth " << info.depth
           << " seldepth " << info.selDepth
           << " multipv " << info.multiPV
           << " score " << Stockfish::UCIEngine::format_score(info.score);
        if (showWDL) {
            ss << " wdl " << info.wdl;
        }
        if (!info.bound.empty()) {
            ss << " " << info.bound;
        }
        ss << " nodes " << info.nodes
           << " nps " << info.nps
           << " hashfull " << info.hashfull
           << " tbhits " << info.tbHits
           << " time " << info.timeMs
           << " pv " << info.pv;
        pushOutput(ss.str());
    });

    engine_->set_on_bestmove([this](std::string_view bestmove, std::string_view ponder) {
        std::ostringstream ss;
        ss << "bestmove " << bestmove;
        if (!ponder.empty()) {
            ss << " ponder " << ponder;
        }
        pushOutput(ss.str());
    });

    workerThread_ = std::thread(&ShahmatUciSession::workerLoop, this);
}

ShahmatUciSession::~ShahmatUciSession() {
    shutdown();
}

void ShahmatUciSession::pushOutput(const std::string& line) {
    {
        std::lock_guard<std::mutex> lock(outMutex_);
        if (outQueue_.size() > 8192) {
            outQueue_.pop_front();
        }
        outQueue_.push_back(line);
    }
    outCv_.notify_one();
}

void ShahmatUciSession::sendCommand(const std::string& commandLine) {
    // Handle urgent "stop" immediately without waiting behind queued commands
    std::istringstream iss(commandLine);
    std::string firstToken;
    iss >> std::skipws >> firstToken;
    if (firstToken == "stop") {
        if (engine_) {
            engine_->stop();
        }
        return;
    }
    if (firstToken == "quit") {
        shutdown();
        return;
    }

    {
        std::lock_guard<std::mutex> lock(cmdMutex_);
        cmdQueue_.push_back(commandLine);
    }
    cmdCv_.notify_one();
}

std::string ShahmatUciSession::pollLine(int timeoutMs) {
    std::unique_lock<std::mutex> lock(outMutex_);
    if (outQueue_.empty()) {
        if (timeoutMs <= 0) {
            return "";
        }
        outCv_.wait_for(lock, std::chrono::milliseconds(timeoutMs),
                        [this]() { return !outQueue_.empty() || !running_; });
    }
    if (outQueue_.empty()) {
        return "";
    }
    std::string front = std::move(outQueue_.front());
    outQueue_.pop_front();
    return front;
}

void ShahmatUciSession::stopSearch() {
    if (engine_) {
        engine_->stop();
    }
}

void ShahmatUciSession::shutdown() {
    bool expected = true;
    {
        std::lock_guard<std::mutex> lock(cmdMutex_);
        if (!running_) {
            expected = false;
        } else {
            running_ = false;
        }
    }
    if (expected) {
        if (engine_) {
            engine_->stop();
        }
        cmdCv_.notify_all();
        outCv_.notify_all();
    }
    if (workerThread_.joinable()) {
        workerThread_.join();
    }
    if (engine_) {
        engine_->wait_for_search_finished();
    }
}

void ShahmatUciSession::workerLoop() {
    while (true) {
        std::string cmd;
        {
            std::unique_lock<std::mutex> lock(cmdMutex_);
            cmdCv_.wait(lock, [this]() { return !cmdQueue_.empty() || !running_; });
            if (!running_ && cmdQueue_.empty()) {
                break;
            }
            cmd = std::move(cmdQueue_.front());
            cmdQueue_.pop_front();
        }
        handleCommand(cmd);
    }
}

void ShahmatUciSession::handleCommand(const std::string& cmd) {
    std::istringstream is(cmd);
    std::string token;
    is >> std::skipws >> token;

    if (token.empty() || token[0] == '#') {
        return;
    }

    if (token == "uci") {
        std::ostringstream ss;
        ss << "id name " << Stockfish::engine_info(true) << "\n"
           << engine_->get_options();
        std::istringstream lines(ss.str());
        std::string l;
        while (std::getline(lines, l)) {
            if (!l.empty()) {
                pushOutput(l);
            }
        }
        pushOutput("uciok");
    } else if (token == "isready") {
        engine_->wait_for_search_finished();
        pushOutput("readyok");
    } else if (token == "ucinewgame") {
        engine_->search_clear();
    } else if (token == "setoption") {
        engine_->wait_for_search_finished();
        engine_->get_options().setoption(is);
    } else if (token == "position") {
        engine_->wait_for_search_finished();
        std::string subToken, fen;
        is >> subToken;
        if (subToken == "startpos") {
            fen = kStartFEN;
            is >> subToken; // consume optional "moves"
        } else if (subToken == "fen") {
            while (is >> subToken && subToken != "moves") {
                fen += subToken + " ";
            }
        } else {
            return;
        }
        std::vector<std::string> moves;
        while (is >> subToken) {
            moves.push_back(subToken);
        }
        engine_->set_position(fen, moves);
    } else if (token == "go") {
        engine_->wait_for_search_finished();
        auto limits = parseUciLimits(is);
        if (limits.perft) {
            auto nodes = engine_->perft(engine_->fen(), limits.perft,
                                        engine_->get_options()["UCI_Chess960"]);
            pushOutput("Nodes searched: " + std::to_string(nodes));
        } else {
            engine_->go(limits);
        }
    } else if (token == "d") {
        engine_->wait_for_search_finished();
        std::istringstream lines(engine_->visualize());
        std::string l;
        while (std::getline(lines, l)) {
            pushOutput(l);
        }
    } else if (token == "ponderhit") {
        engine_->set_ponderhit(false);
    }
}

} // namespace shahmat
