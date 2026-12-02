#include <unistd.h>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cstdint>
#include <signal.h>
#include <unwind.h>
#include <dlfcn.h>
#include <cxxabi.h>
#include <android/log.h>

struct BtState { void** cur; void** end; };

static _Unwind_Reason_Code bt_cb(struct _Unwind_Context* ctx, void* arg) {
  BtState* st = (BtState*) arg;
  uintptr_t pc = _Unwind_GetIP(ctx);
  if(pc) {
    if(st->cur == st->end) return _URC_END_OF_STACK;
    *st->cur++ = (void*) pc;
  }
  return _URC_NO_REASON;
}

static void crash_handler(int sig, siginfo_t* info, void*) {
  void* frames[48];
  BtState st = { frames, frames + 48 };
  _Unwind_Backtrace(bt_cb, &st);
  int n = (int) (st.cur - frames);
  FILE* f = fopen("pikifen_crash.txt", "w");
  char line[600];
  snprintf(line, sizeof(line), "Signal %d, fault address %p", sig, info ? info->si_addr : nullptr);
  __android_log_print(ANDROID_LOG_FATAL, "PikifenCrash", "%s", line);
  if(f) fprintf(f, "%s\n", line);
  for(int i = 0; i < n; i++) {
    Dl_info d;
    const char* lib = "?";
    const char* name = "?";
    char* dem = nullptr;
    long off = 0;
    if(dladdr(frames[i], &d)) {
      if(d.dli_fname) {
        const char* sl = strrchr(d.dli_fname, '/');
        lib = sl ? sl + 1 : d.dli_fname;
      }
      if(d.dli_sname) {
        int status = 0;
        dem = abi::__cxa_demangle(d.dli_sname, nullptr, nullptr, &status);
        name = dem ? dem : d.dli_sname;
        off = (long) ((char*) frames[i] - (char*) d.dli_saddr);
      } else {
        off = (long) ((char*) frames[i] - (char*) d.dli_fbase);
      }
    }
    snprintf(line, sizeof(line), "#%d %s %s +%ld", i, lib, name, off);
    __android_log_print(ANDROID_LOG_FATAL, "PikifenCrash", "%s", line);
    if(f) fprintf(f, "%s\n", line);
  }
  if(f) fclose(f);
  signal(sig, SIG_DFL);
  raise(sig);
}

__attribute__((constructor)) static void pikifen_android_init() {
  chdir("/data/data/com.pikifen.android/files");
  freopen("pikifen_stdout.txt", "w", stdout);
  dup2(fileno(stdout), fileno(stderr));
  setvbuf(stdout, nullptr, _IOLBF, 0);
  setvbuf(stderr, nullptr, _IONBF, 0);

  static char altstack[65536];
  stack_t ss;
  ss.ss_sp = altstack;
  ss.ss_size = sizeof(altstack);
  ss.ss_flags = 0;
  sigaltstack(&ss, nullptr);
  struct sigaction sa;
  memset(&sa, 0, sizeof(sa));
  sa.sa_sigaction = crash_handler;
  sa.sa_flags = SA_SIGINFO | SA_ONSTACK;
  sigemptyset(&sa.sa_mask);
  int sigs[] = { SIGSEGV, SIGABRT, SIGBUS, SIGFPE, SIGILL };
  for(int s : sigs) sigaction(s, &sa, nullptr);
}
