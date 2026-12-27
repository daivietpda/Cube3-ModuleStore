// SPDX-License-Identifier: GPL-2.0-or-later
/*
 * fsck.exfat for Fire OS: Fire OS runs "fsck.exfat -y <device>" before it mounts an exFAT drive and
 * refuses the drive if this fails or is missing.
 *
 * This one only looks. It opens the device read-only, checks that the first sector is an exFAT boot
 * sector and answers "fine". It never repairs, whatever options it is given, so it cannot change a
 * file on the drive. The kernel's own exFAT driver checks the rest when it mounts.
 */
#include <errno.h>
#include <fcntl.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

enum { OK = 0, OPERATION_ERROR = 8, USAGE_ERROR = 16 };

int main(int argc, char **argv)
{
	const char *dev = NULL;
	unsigned char b[512];
	size_t got = 0;
	int fd, i;

	for (i = 1; i < argc; i++)
		if (argv[i][0] != '-')
			dev = argv[i];
	if (!dev) {
		fprintf(stderr, "Usage: fsck.exfat [-y] <device>   (looks only, never repairs)\n");
		return USAGE_ERROR;
	}

	fd = open(dev, O_RDONLY | O_CLOEXEC);
	if (fd < 0) {
		fprintf(stderr, "fsck.exfat: cannot open %s: %s\n", dev, strerror(errno));
		return OPERATION_ERROR;
	}
	while (got < sizeof(b)) {
		ssize_t n = read(fd, b + got, sizeof(b) - got);

		if (n < 0 && errno == EINTR)
			continue;
		if (n <= 0)
			break;
		got += n;
	}
	close(fd);

	if (got < sizeof(b) || memcmp(b + 3, "EXFAT   ", 8) || b[510] != 0x55 || b[511] != 0xAA) {
		fprintf(stderr, "fsck.exfat: %s has no exFAT boot sector\n", dev);
		return OPERATION_ERROR;
	}
	/* VolumeFlags, bit 1: the drive was not ejected cleanly last time. */
	printf("fsck.exfat: %s is exFAT%s, nothing changed\n", dev,
	       b[106] & 2 ? ", not ejected cleanly last time" : "");
	return OK;
}
