cmake_minimum_required(VERSION 3.22.1)
project(shahmat_engine LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

set(SF_DIR "${CMAKE_CURRENT_SOURCE_DIR}/stockfish")

set(STOCKFISH_SOURCES
    ${SF_DIR}/benchmark.cpp
    ${SF_DIR}/bitboard.cpp
    ${SF_DIR}/engine.cpp
    ${SF_DIR}/evaluate.cpp
    ${SF_DIR}/memory.cpp
    ${SF_DIR}/misc.cpp
    ${SF_DIR}/movegen.cpp
    ${SF_DIR}/movepick.cpp
    ${SF_DIR}/position.cpp
    ${SF_DIR}/score.cpp
    ${SF_DIR}/search.cpp
    ${SF_DIR}/thread.cpp
    ${SF_DIR}/timeman.cpp
    ${SF_DIR}/tt.cpp
    ${SF_DIR}/tune.cpp
    ${SF_DIR}/uci.cpp
    ${SF_DIR}/ucioption.cpp
    ${SF_DIR}/nnue/network.cpp
    ${SF_DIR}/nnue/nnue_misc.cpp
    ${SF_DIR}/nnue/features/half_ka_v2_hm.cpp
    ${SF_DIR}/syzygy/tbprobe.cpp
)

add_compile_definitions(NNUE_EMBEDDING_OFF NDEBUG IS_64BIT)

if(CMAKE_SYSTEM_PROCESSOR MATCHES "aarch64|arm64")
    add_compile_definitions(USE_NEON=8)
elseif(CMAKE_SYSTEM_PROCESSOR MATCHES "x86_64|AMD64")
    add_compile_definitions(USE_SSE2 USE_SSSE3 USE_SSE41 USE_POPCNT)
    add_compile_options(-msse2 -mssse3 -msse4.1 -mpopcnt)
endif()

add_compile_options(-O3 -funroll-loops -fPIC)

if(ANDROID)
    add_library(shahmat_engine SHARED
        ${STOCKFISH_SOURCES}
        ${CMAKE_CURRENT_SOURCE_DIR}/shahmat_uci_session.cpp
        ${CMAKE_CURRENT_SOURCE_DIR}/shahmat_engine_jni.cpp
    )
    target_include_directories(shahmat_engine PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${SF_DIR}
    )
    find_library(log-lib log)
    target_link_libraries(shahmat_engine ${log-lib} atomic)
    # 16KB page-size alignment for Android 15+ compatibility
    target_link_options(shahmat_engine PRIVATE "-Wl,-z,max-page-size=16384")
else()
    find_package(Threads REQUIRED)
    add_library(shahmat_engine_host SHARED
        ${STOCKFISH_SOURCES}
        ${CMAKE_CURRENT_SOURCE_DIR}/shahmat_uci_session.cpp
    )
    target_include_directories(shahmat_engine_host PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${SF_DIR}
    )
    target_link_libraries(shahmat_engine_host PRIVATE Threads::Threads)

    add_executable(shahmat_stockfish_cli
        ${STOCKFISH_SOURCES}
        ${SF_DIR}/main.cpp
    )
    target_include_directories(shahmat_stockfish_cli PRIVATE ${SF_DIR})
    target_link_libraries(shahmat_stockfish_cli PRIVATE Threads::Threads)
endif()
