/*
 * Copyright (c) Andre 'Espyo' Silva 2013.
 * The following source file belongs to the open-source project Pikifen.
 * Please read the included README and LICENSE files for more information.
 * Pikmin is copyright (c) Nintendo.
 *
 * === FILE DESCRIPTION ===
 * Program start and main loop.
 */

#include "core/game.hpp"

#ifdef __ANDROID__
#include <unistd.h>
#include <stdio.h>
#include <android/log.h>
#endif


/**
 * @brief Main function. It calls the game class's functions to initialize
 * and run the game.
 *
 * @param argc Command line argument count. Unused.
 * @param argv Command line argument values. Unused.
 * @return 0 if everything went well, or an error number otherwise.
 */
int main(int argc, char** argv) {
#ifdef __ANDROID__
    const char* dir = "/data/data/com.pikifen.android/files";
    chdir(dir);
    freopen("/data/data/com.pikifen.android/files/pikifen_stdout.txt", "w", stdout);
    freopen("/data/data/com.pikifen.android/files/pikifen_stdout.txt", "a", stderr);
    setvbuf(stdout, NULL, _IONBF, 0);
    setvbuf(stderr, NULL, _IONBF, 0);
    char cwd[512];
    getcwd(cwd, sizeof cwd);
    __android_log_print(ANDROID_LOG_WARN, "pikifen", "main: cwd=%s", cwd);
#endif

    int gameStartResult = game.start();

#ifdef __ANDROID__
    __android_log_print(
        ANDROID_LOG_WARN, "pikifen", "game.start() retornou %d", gameStartResult
    );
#endif

    if(gameStartResult != 0) {
        return gameStartResult;
    }
    
    game.mainLoop();
    
    game.shutdown();
    
    return 0;
}
