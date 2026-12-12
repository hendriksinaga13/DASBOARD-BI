cmake_minimum_required(VERSION 3.21)

project(M245SalesIntelligenceDesktop
    VERSION 6.19.0
    DESCRIPTION "M245 Sales Intelligence — C++17 Desktop Core Engines & Qt 6 Widgets Workbench"
    LANGUAGES CXX
)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

option(M245_BUILD_GUI "Build Qt 6 Widgets Desktop Application" ON)
option(M245_BUILD_TESTS "Build pure C++17 core engine unit tests" ON)

# ---------------------------------------------------------------------------
# 1. Pure C++17 Core BI Engine Library (Zero external dependencies)
# ---------------------------------------------------------------------------
add_library(m245_core STATIC
    src/engine/M245Models.h
    src/engine/M245Formatters.h
    src/engine/M245Parser.h
    src/engine/M245Parser.cpp
    src/engine/M245FilterEngine.h
    src/engine/M245FilterEngine.cpp
    src/engine/M245AnalyticsEngine.h
    src/engine/M245AnalyticsEngine.cpp
)

target_include_directories(m245_core
    PUBLIC
        ${CMAKE_CURRENT_SOURCE_DIR}/src
)

if (MSVC)
    target_compile_options(m245_core PRIVATE /W4 /utf-8)
else()
    target_compile_options(m245_core PRIVATE -Wall -Wextra -Wpedantic)
endif()

# ---------------------------------------------------------------------------
# 2. Qt 6 Widgets Windows Desktop Application (SQLite + Full-Table PNG/PDF/CSV)
# ---------------------------------------------------------------------------
if (M245_BUILD_GUI)
    find_package(Qt6 6.4 REQUIRED COMPONENTS Widgets Sql Gui)
    qt_standard_project_setup()

    set(CMAKE_AUTOMOC ON)
    set(CMAKE_AUTORCC ON)
    set(CMAKE_AUTOUIC ON)

    qt_add_executable(M245Desktop
        WIN32
        src/main.cpp
        src/engine/M245Database.h
        src/engine/M245Database.cpp
        src/engine/M245ExportEngine.h
        src/engine/M245ExportEngine.cpp
        src/ui/M245Theme.h
        src/ui/MainWindow.h
        src/ui/MainWindow.cpp
    )

    target_link_libraries(M245Desktop
        PRIVATE
            m245_core
            Qt6::Widgets
            Qt6::Sql
            Qt6::Gui
    )

    if (MSVC)
        target_compile_options(M245Desktop PRIVATE /W4 /utf-8)
    else()
        target_compile_options(M245Desktop PRIVATE -Wall -Wextra)
    endif()
endif()

# ---------------------------------------------------------------------------
# 3. Pure C++17 Engine Self-Test Target (Runnable without Qt via CTest)
# ---------------------------------------------------------------------------
if (M245_BUILD_TESTS)
    enable_testing()
    add_executable(m245_engine_tests
        tests/EngineSelfTest.cpp
    )
    target_link_libraries(m245_engine_tests PRIVATE m245_core)
    if (MSVC)
        target_compile_options(m245_engine_tests PRIVATE /W4 /utf-8)
    else()
        target_compile_options(m245_engine_tests PRIVATE -Wall -Wextra -Wpedantic)
    endif()
    add_test(NAME M245CoreEngineSelfTest COMMAND m245_engine_tests)
endif()
