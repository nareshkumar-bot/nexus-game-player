#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <ctype.h>
#include <unistd.h>
#include <fcntl.h>
#include <errno.h>
#include <signal.h>
#include <poll.h>
#include <linux/input.h>
#include <sys/ioctl.h>

#define MAX_DEVS 64
#define PID_FILE "/data/local/tmp/nexus_grab.pid"

static int fds[MAX_DEVS];
static int ev_nums[MAX_DEVS];
static int grabbed[MAX_DEVS];
static int dev_is_mouse[MAX_DEVS];
static int dev_acc_x[MAX_DEVS];
static int dev_acc_y[MAX_DEVS];
static int nfds = 0;
static int last_nfds = -1;
static int last_grabbed = -1;
static volatile int running = 1;

static void handle_sig(int s) { (void)s; running = 0; }

static int has_bit(const unsigned long *arr, int bit) {
    return (int)((arr[bit / (8 * sizeof(long))] >> (bit % (8 * sizeof(long)))) & 1UL);
}

static int contains_ci(const char *hay, const char *needle) {
    if (!hay || !needle || !*needle) return 0;
    size_t nlen = strlen(needle);
    for (const char *p = hay; *p; p++) {
        size_t i = 0;
        while (i < nlen && p[i] && tolower((unsigned char)p[i]) == tolower((unsigned char)needle[i])) i++;
        if (i == nlen) return 1;
    }
    return 0;
}

static void claim_pid_file() {
    FILE *rf = fopen(PID_FILE, "r");
    if (rf) {
        int old_pid = 0;
        if (fscanf(rf, "%d", &old_pid) == 1 && old_pid > 1 && old_pid != (int)getpid()) {
            kill(old_pid, SIGTERM);
            usleep(60000);
            kill(old_pid, SIGKILL);
            usleep(30000);
        }
        fclose(rf);
    }
    FILE *wf = fopen(PID_FILE, "w");
    if (wf) { fprintf(wf, "%d\n", (int)getpid()); fclose(wf); }
}

static void release_pid_file() {
    FILE *rf = fopen(PID_FILE, "r");
    if (rf) {
        int pid = 0;
        int ok = (fscanf(rf, "%d", &pid) == 1 && pid == (int)getpid());
        fclose(rf);
        if (ok) unlink(PID_FILE);
    }
}

static int already_open(int num) {
    for (int i = 0; i < nfds; i++) if (ev_nums[i] == num) return 1;
    return 0;
}

static void emit_status() {
    int gcount = 0;
    for (int i = 0; i < nfds; i++) if (grabbed[i]) gcount++;
    if (nfds != last_nfds || gcount != last_grabbed) {
        last_nfds = nfds;
        last_grabbed = gcount;
        printf("S %d %d\n", nfds, gcount);
    }
}

static void remove_dev(int idx) {
    if (grabbed[idx]) ioctl(fds[idx], EVIOCGRAB, 0);
    close(fds[idx]);
    for (int j = idx; j < nfds - 1; j++) {
        fds[j] = fds[j + 1];
        ev_nums[j] = ev_nums[j + 1];
        grabbed[j] = grabbed[j + 1];
        dev_is_mouse[j] = dev_is_mouse[j + 1];
        dev_acc_x[j] = dev_acc_x[j + 1];
        dev_acc_y[j] = dev_acc_y[j + 1];
    }
    nfds--;
}

static void retry_ungrabbed() {
    for (int i = 0; i < nfds; i++) {
        if (!grabbed[i] && ioctl(fds[i], EVIOCGRAB, 1) == 0) grabbed[i] = 1;
    }
}

static void scan_devices() {
    retry_ungrabbed();
    for (int i = 0; i < 128 && nfds < MAX_DEVS; i++) {
        if (already_open(i)) continue;
        char path[64];
        snprintf(path, sizeof(path), "/dev/input/event%d", i);
        int fd = open(path, O_RDONLY | O_NONBLOCK);
        if (fd < 0) continue;

        char name[128] = {0};
        ioctl(fd, EVIOCGNAME(sizeof(name) - 1), name);
        if (contains_ci(name, "uinput") || contains_ci(name, "virtual") ||
            contains_ci(name, "touchscreen") || contains_ci(name, "sec_touch") ||
            contains_ci(name, "e-pen") || contains_ci(name, "stylus") ||
            contains_ci(name, "gpio_keys") || contains_ci(name, "qpnp_pon") ||
            contains_ci(name, "pwrkey") || contains_ci(name, "headset") ||
            contains_ci(name, "fingerprint") || contains_ci(name, "hall") ||
            contains_ci(name, "sensor") || contains_ci(name, "gyro") ||
            contains_ci(name, "accel") || contains_ci(name, "rotary")) {
            close(fd); continue;
        }

        unsigned long evbits[4] = {0}, relbits[4] = {0};
        unsigned long absbits[ABS_MAX / (8 * sizeof(long)) + 1];
        unsigned long keybits[KEY_MAX / (8 * sizeof(long)) + 1];
        memset(absbits, 0, sizeof(absbits));
        memset(keybits, 0, sizeof(keybits));

        ioctl(fd, EVIOCGBIT(0, sizeof(evbits)), evbits);
        ioctl(fd, EVIOCGBIT(EV_REL, sizeof(relbits)), relbits);
        ioctl(fd, EVIOCGBIT(EV_ABS, sizeof(absbits)), absbits);
        ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(keybits)), keybits);

        if (has_bit(evbits, EV_ABS) && has_bit(absbits, ABS_MT_POSITION_X)) { close(fd); continue; }

        // Strict real mouse check: MUST declare REL_X, REL_Y AND BTN_LEFT
        int is_mouse = has_bit(evbits, EV_REL) && has_bit(relbits, REL_X) && has_bit(relbits, REL_Y)
                    && has_bit(evbits, EV_KEY) && has_bit(keybits, BTN_LEFT);
        int is_kbd = has_bit(evbits, EV_KEY) &&
                     has_bit(keybits, KEY_W) && has_bit(keybits, KEY_A) &&
                     has_bit(keybits, KEY_S) && has_bit(keybits, KEY_D);

        if (is_mouse || is_kbd) {
            int g = (ioctl(fd, EVIOCGRAB, 1) == 0) ? 1 : 0;
            if (!g) { usleep(50000); g = (ioctl(fd, EVIOCGRAB, 1) == 0) ? 1 : 0; }
            fds[nfds] = fd;
            ev_nums[nfds] = i;
            grabbed[nfds] = g;
            dev_is_mouse[nfds] = is_mouse;
            dev_acc_x[nfds] = 0;
            dev_acc_y[nfds] = 0;
            nfds++;
        } else {
            close(fd);
        }
    }
    emit_status();
}

int main() {
    signal(SIGINT, handle_sig); signal(SIGTERM, handle_sig); signal(SIGPIPE, handle_sig);
    setvbuf(stdout, NULL, _IONBF, 0);
    claim_pid_file();
    scan_devices();

    int ticks = 0;
    struct input_event ev;
    while (running) {
        if (nfds == 0) { usleep(250000); scan_devices(); continue; }
        struct pollfd pfds[MAX_DEVS];
        for (int i = 0; i < nfds; i++) { pfds[i].fd = fds[i]; pfds[i].events = POLLIN; pfds[i].revents = 0; }
        int r = poll(pfds, nfds, 50);
        if (++ticks >= 20) { ticks = 0; scan_devices(); }
        if (r <= 0) continue;

        for (int i = nfds - 1; i >= 0; i--) {
            if (pfds[i].revents & (POLLERR | POLLHUP | POLLNVAL)) { remove_dev(i); emit_status(); continue; }
            if (!(pfds[i].revents & POLLIN)) continue;
            while (1) {
                ssize_t n = read(fds[i], &ev, sizeof(ev));
                if (n == (ssize_t)sizeof(ev)) {
                    if (ev.type == EV_KEY && (ev.value == 0 || ev.value == 1)) {
                        if (printf("K %d %d\n", ev.code, ev.value) < 0) { running = 0; break; }
                    } else if (ev.type == EV_REL && dev_is_mouse[i]) {
                        if (ev.code == REL_X) dev_acc_x[i] += ev.value;
                        else if (ev.code == REL_Y) dev_acc_y[i] += ev.value;
                        else if (ev.code == REL_WHEEL && ev.value != 0) {
                            if (printf("W %d\n", ev.value) < 0) { running = 0; break; }
                        }
                    } else if (ev.type == EV_SYN && dev_is_mouse[i]) {
                        if (ev.code == SYN_DROPPED) {
                            dev_acc_x[i] = 0; dev_acc_y[i] = 0;
                        } else if (ev.code == SYN_REPORT && (dev_acc_x[i] != 0 || dev_acc_y[i] != 0)) {
                            if (printf("R %d %d\n", dev_acc_x[i], dev_acc_y[i]) < 0) { running = 0; break; }
                            dev_acc_x[i] = 0; dev_acc_y[i] = 0;
                        }
                    }
                } else {
                    if (n == 0 || (n < 0 && errno != EAGAIN && errno != EINTR)) { remove_dev(i); emit_status(); }
                    break;
                }
            }
        }
    }
    for (int i = 0; i < nfds; i++) { if (grabbed[i]) ioctl(fds[i], EVIOCGRAB, 0); close(fds[i]); }
    release_pid_file();
    return 0;
}
