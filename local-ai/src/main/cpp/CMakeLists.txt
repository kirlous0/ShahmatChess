cmake_minimum_required(VERSION 3.22.1)
project(shahmat_llm LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Optional external llama.cpp path when rebuilding GGUF engine from source;
# prebuilt stripped libshahmat_llm.so with full llama.cpp GGUF support is also
# provided under src/main/jniLibs/{arm64-v8a,x86_64}/.
if(DEFINED LLAMA_CPP_DIR AND EXISTS "${LLAMA_CPP_DIR}/include/llama.h")
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    add_subdirectory("${LLAMA_CPP_DIR}" llama_cpp_build EXCLUDE_FROM_ALL)

    add_library(shahmat_llm SHARED shahmat_llm_jni.cpp)
    target_compile_definitions(shahmat_llm PRIVATE SHAHMAT_HAS_LLAMA_CPP=1)
    target_include_directories(shahmat_llm PRIVATE
        "${LLAMA_CPP_DIR}/include"
        "${LLAMA_CPP_DIR}/ggml/include"
    )
    find_library(log-lib log)
    target_link_libraries(shahmat_llm PRIVATE llama ggml ggml-cpu ggml-base ${log-lib})
    target_link_options(shahmat_llm PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,--gc-sections" "-s")
else()
    add_library(shahmat_llm SHARED shahmat_llm_jni.cpp)
    find_library(log-lib log)
    target_link_libraries(shahmat_llm PRIVATE ${log-lib})
    target_link_options(shahmat_llm PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,--gc-sections" "-s")
endif()
