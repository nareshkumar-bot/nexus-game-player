#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <fcntl.h>
#include <signal.h>
#include <poll.h>
#include <linux/input.h>
#include <sys/ioctl.h>

#define MAX_DEVS 24
static int fds[MAX_DEVS];
static int nfds = 0;
static volatile int running = 1;

static void handle_sig(int s) { (void)s; running = 0; }

static int has_bit(const unsigned long *arr, int bit) {
    return (arr[bit / (8 * sizeof(long))] >> (bit % (8 * sizeof(long)))) & 1;
}

int main() {
    signal(SIGINT, handle_sig);
    signal(SIGTERM, handle_sig);
    signal(SIGPIPE, handle_sig);
    setvbuf(stdout, NULL, _IONBF, 0);

    for (int i = 0; i < 64 && nfds < MAX_DEVS; i++) {
        char path[64];
        snprintf(path, sizeof(path), "/dev/input/event%d", i);
        int fd = open(path, O_RDONLY | O_NONBLOCK);
        if (fd < 0) continue;

        unsigned long evbits[4] = {0};
        unsigned long relbits[4] = {0};
        unsigned long keybits[KEY_MAX / (8 * sizeof(long)) + 1] = {0};
        ioctl(fd, EVIOCGBIT(0, sizeof(evbits)), evbits);
        ioctl(fd, EVIOCGBIT(EV_REL, sizeof(relbits)), relbits);
        ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(keybits)), keybits);

        int is_mouse = has_bit(evbits, EV_REL) && has_bit(relbits, REL_X) && has_bit(relbits, REL_Y);
        int is_kbd = has_bit(evbits, EV_KEY) && has_bit(keybits, KEY_A) && has_bit(keybits, KEY_W);

        if (is_mouse || is_kbd) {
            if (ioctl(fd, EVIOCGRAB, 1) == 0) fds[nfds++] = fd;
            else close(fd);
        } else {
            close(fd);
        }
    }

    struct pollfd pfds[MAX_DEVS];
    for (int i = 0; i < nfds; i++) { pfds[i].fd = fds[i]; pfds[i].events = POLLIN; }

    int accX = 0, accY = 0;
    struct input_event ev;
    while (running && nfds > 0) {
        if (poll(pfds, nfds, 50) <= 0) continue;
        for (int i = 0; i < nfds; i++) {
            if (!(pfds[i].revents & POLLIN)) continue;
            while (read(pfds[i].fd, &ev, sizeof(ev)) == sizeof(ev)) {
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
            }
        }
    }

    for (int i = 0; i < nfds; i++) { ioctl(fds[i], EVIOCGRAB, 0); close(fds[i]); }
    return 0;
}
