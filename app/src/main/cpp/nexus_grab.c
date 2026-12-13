#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <fcntl.h>
#include <errno.h>
#include <signal.h>
#include <poll.h>
#include <linux/input.h>
#include <sys/ioctl.h>

#define MAX_DEVS 24
static int fds[MAX_DEVS];
static int ev_nums[MAX_DEVS];
static int nfds = 0;
static volatile int running = 1;

static void handle_sig(int s) { (void)s; running = 0; }

static int has_bit(const unsigned long *arr, int bit) {
    return (int)((arr[bit / (8 * sizeof(long))] >> (bit % (8 * sizeof(long)))) & 1UL);
}

static int already_open(int num) {
    for (int i = 0; i < nfds; i++) if (ev_nums[i] == num) return 1;
    return 0;
}

static void remove_dev(int idx) {
    ioctl(fds[idx], EVIOCGRAB, 0);
    close(fds[idx]);
    for (int j = idx; j < nfds - 1; j++) {
        fds[j] = fds[j + 1];
        ev_nums[j] = ev_nums[j + 1];
    }
    nfds--;
}

static void scan_devices() {
    for (int i = 0; i < 128 && nfds < MAX_DEVS; i++) {
        if (already_open(i)) continue;
        char path[64];
        snprintf(path, sizeof(path), "/dev/input/event%d", i);
        int fd = open(path, O_RDONLY | O_NONBLOCK);
        if (fd < 0) continue;

        unsigned long evbits[4] = {0};
        unsigned long relbits[4] = {0};
        unsigned long absbits[ABS_MAX / (8 * sizeof(long)) + 1];
        unsigned long keybits[KEY_MAX / (8 * sizeof(long)) + 1];
        memset(absbits, 0, sizeof(absbits));
        memset(keybits, 0, sizeof(keybits));

        ioctl(fd, EVIOCGBIT(0, sizeof(evbits)), evbits);
        ioctl(fd, EVIOCGBIT(EV_REL, sizeof(relbits)), relbits);
        ioctl(fd, EVIOCGBIT(EV_ABS, sizeof(absbits)), absbits);
        ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(keybits)), keybits);

        int is_touch = has_bit(evbits, EV_ABS) && has_bit(absbits, ABS_MT_POSITION_X);
        if (is_touch) { close(fd); continue; }

        int is_mouse = (has_bit(evbits, EV_REL) && has_bit(relbits, REL_X) && has_bit(relbits, REL_Y))
                    || (has_bit(evbits, EV_KEY) && has_bit(keybits, BTN_LEFT));
        int is_kbd = has_bit(evbits, EV_KEY) &&
                     (has_bit(keybits, KEY_A) || has_bit(keybits, KEY_W) || has_bit(keybits, KEY_SPACE) || has_bit(keybits, KEY_ENTER));

        if (is_mouse || is_kbd) {
            if (ioctl(fd, EVIOCGRAB, 1) == 0) {
                fds[nfds] = fd;
                ev_nums[nfds] = i;
                nfds++;
            } else {
                close(fd);
            }
        } else {
            close(fd);
        }
    }
}

int main() {
    signal(SIGINT, handle_sig);
    signal(SIGTERM, handle_sig);
    signal(SIGPIPE, handle_sig);
    setvbuf(stdout, NULL, _IONBF, 0);

    scan_devices();
    int ticks = 0;
    int accX = 0, accY = 0;
    struct input_event ev;

    while (running) {
        if (nfds == 0) {
            usleep(300000);
            scan_devices();
            continue;
        }
        struct pollfd pfds[MAX_DEVS];
        for (int i = 0; i < nfds; i++) { pfds[i].fd = fds[i]; pfds[i].events = POLLIN; pfds[i].revents = 0; }

        int r = poll(pfds, nfds, 50);
        ticks++;
        if (ticks >= 20) { ticks = 0; scan_devices(); }
        if (r <= 0) continue;

        for (int i = nfds - 1; i >= 0; i--) {
            if (pfds[i].revents & (POLLERR | POLLHUP | POLLNVAL)) {
                remove_dev(i);
                continue;
            }
            if (!(pfds[i].revents & POLLIN)) continue;
            while (1) {
                ssize_t n = read(fds[i], &ev, sizeof(ev));
                if (n == (ssize_t)sizeof(ev)) {
                    if (ev.type == EV_KEY && (ev.value == 0 || ev.value == 1)) {
                        if (printf("K %d %d\n", ev.code, ev.value) < 0) { running = 0; break; }
                    } else if (ev.type == EV_REL) {
                        if (ev.code == REL_X) accX += ev.value;
                        else if (ev.code == REL_Y) accY += ev.value;
                        else if (ev.code == REL_WHEEL && ev.value != 0) {
                            if (printf("W %d\n", ev.value) < 0) { running = 0; break; }
                        }
                    } else if (ev.type == EV_SYN && (accX != 0 || accY != 0)) {
                        if (printf("R %d %d\n", accX, accY) < 0) { running = 0; break; }
                        accX = 0; accY = 0;
                    }
                } else {
                    if (n == 0 || (n < 0 && errno != EAGAIN && errno != EINTR)) remove_dev(i);
                    break;
                }
            }
        }
    }

    for (int i = 0; i < nfds; i++) { ioctl(fds[i], EVIOCGRAB, 0); close(fds[i]); }
    return 0;
}
