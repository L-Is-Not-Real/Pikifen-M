#include <unistd.h>
#include <fcntl.h>
#include <cstdio>
#include <cstring>
#include <cstdint>
#include <signal.h>
#include <dlfcn.h>
#include <ucontext.h>

static struct sigaction old_actions[65];
static int crash_fd = -1;

static void wr(const char* s) {
  if(crash_fd >= 0) write(crash_fd, s, strlen(s));
}

static void wr_hex(const char* label, unsigned long v) {
  char buf[96];
  int n = 0;
  for(const char* p = label; *p && n < 60; p++) buf[n++] = *p;
  buf[n++] = '0';
  buf[n++] = 'x';
  bool started = false;
  for(int sh = (int) sizeof(v) * 8 - 4; sh >= 0; sh -= 4) {
    int d = (int) ((v >> sh) & 0xf);
    if(d || started || sh == 0) {
      started = true;
      buf[n++] = "0123456789abcdef"[d];
    }
  }
  buf[n++] = '\n';
  if(crash_fd >= 0) write(crash_fd, buf, n);
}

static void wr_addr(const char* label, unsigned long addr) {
  wr_hex(label, addr);
  Dl_info d;
  if(addr && dladdr((void*) addr, &d)) {
    const char* lib = d.dli_fname ? d.dli_fname : "?";
    const char* sl = strrchr(lib, '/');
    wr("   lib=");
    wr(sl ? sl + 1 : lib);
    wr("\n   sym=");
    wr(d.dli_sname ? d.dli_sname : "?");
    wr("\n");
    wr_hex("   offset_in_lib=", addr - (unsigned long) d.dli_fbase);
    if(d.dli_saddr) {
      wr_hex("   offset_in_sym=", addr - (unsigned long) d.dli_saddr);
    }
  }
}

static void crash_handler(int sig, siginfo_t* info, void* ctx) {
  alarm(3);
  wr("=== crash nativo ===\n");
  wr_hex("signal=", (unsigned long) sig);
  wr_hex("fault_address=", info ? (unsigned long) info->si_addr : 0);
#if defined(__aarch64__)
  ucontext_t* uc = (ucontext_t*) ctx;
  wr_addr("pc=", (unsigned long) uc->uc_mcontext.pc);
  wr_addr("lr=", (unsigned long) uc->uc_mcontext.regs[30]);
  wr_hex("sp=", (unsigned long) uc->uc_mcontext.sp);
#endif
  alarm(0);
  sigaction(sig, &old_actions[sig], nullptr);
}

__attribute__((constructor)) static void pikifen_android_init() {
  chdir("/data/data/com.pikifen.android/files");
  crash_fd = open("pikifen_crash.txt", O_WRONLY | O_CREAT | O_TRUNC, 0644);
  freopen("pikifen_stdout.txt", "w", stdout);
  dup2(fileno(stdout), fileno(stderr));
  setvbuf(stdout, nullptr, _IOLBF, 0);
  setvbuf(stderr, nullptr, _IONBF, 0);

  struct sigaction sa;
  memset(&sa, 0, sizeof(sa));
  sa.sa_sigaction = crash_handler;
  sa.sa_flags = SA_SIGINFO | SA_ONSTACK;
  sigemptyset(&sa.sa_mask);
  int sigs[] = { SIGSEGV, SIGABRT, SIGBUS, SIGFPE, SIGILL };
  for(int s : sigs) sigaction(s, &sa, &old_actions[s]);
}
