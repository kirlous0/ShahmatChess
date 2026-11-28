#ifndef SHAHMAT_UCI_SESSION_H
#define SHAHMAT_UCI_SESSION_H

#include <condition_variable>
#include <deque>
#include <memory>
#include <mutex>
#include <sstream>
#include <string>
#include <thread>

#include "stockfish/engine.h"

namespace shahmat {

class ShahmatUciSession {
public:
    explicit ShahmatUciSession(const std::string& nnueDir);
    ~ShahmatUciSession();

    void sendCommand(const std::string& commandLine);
    // Blocks up to timeoutMs waiting for next UCI output line; returns empty string on timeout.
    std::string pollLine(int timeoutMs);
    void stopSearch();
    void shutdown();

private:
    void pushOutput(const std::string& line);
    void workerLoop();
    void handleCommand(const std::string& cmd);

    std::string nnueDirectory_;
    std::unique_ptr<Stockfish::Engine> engine_;

    std::mutex outMutex_;
    std::condition_variable outCv_;
    std::deque<std::string> outQueue_;

    std::mutex cmdMutex_;
    std::condition_variable cmdCv_;
    std::deque<std::string> cmdQueue_;
    bool running_{true};
    std::thread workerThread_;
};

} // namespace shahmat

#endif // SHAHMAT_UCI_SESSION_H
