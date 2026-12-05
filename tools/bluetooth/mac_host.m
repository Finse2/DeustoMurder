// Experimental RFCOMM -> loopback TCP bridge. macOS host, one remote guest.
#import <Foundation/Foundation.h>
#import <IOBluetooth/IOBluetooth.h>
#include <sys/socket.h>
#include <netinet/in.h>
#include <arpa/inet.h>
#include <fcntl.h>
#include <unistd.h>
#include <errno.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static volatile sig_atomic_t stopping = 0;
static void handleSignal(int sig) { (void)sig; stopping = 1; }
static const NSUInteger bufferLimit = 8 * 1024 * 1024;
static const unsigned char accepted = 0x06;

@interface Bridge : NSObject
@property(nonatomic, strong) IOBluetoothRFCOMMChannel *channel;
@property(nonatomic, strong) NSMutableData *auth;
@property(nonatomic, strong) NSMutableData *pending;
@property(nonatomic, strong) NSData *secret;
@property(nonatomic, strong) NSDate *deadline;
@property(nonatomic) int tcp;
@property(nonatomic) int port;
@property(nonatomic) BOOL authenticated;
- (void)reset:(BOOL)closeChannel;
- (void)tick;
@end

@implementation Bridge
- (instancetype)init {
    if ((self = [super init])) {
        _tcp = -1;
        _auth = [NSMutableData data];
        _pending = [NSMutableData data];
    }
    return self;
}
- (void)reset:(BOOL)closeChannel {
    IOBluetoothRFCOMMChannel *old = self.channel;
    self.channel = nil;
    self.authenticated = NO;
    self.deadline = nil;
    [self.auth setLength:0];
    [self.pending setLength:0];
    if (self.tcp >= 0) { close(self.tcp); self.tcp = -1; }
    if (old) {
        [old setDelegate:nil];
        if (closeChannel) [old closeChannel];
        fprintf(stderr, "Guest disconnected\n");
    }
}
- (void)opened:(IOBluetoothUserNotification *)notification
        channel:(IOBluetoothRFCOMMChannel *)channel {
    (void)notification;
    if (self.channel) {
        if (self.channel != channel) [channel closeChannel];
        return;
    }
    self.channel = channel;
    self.deadline = [NSDate dateWithTimeIntervalSinceNow:20];
    [channel setDelegate:self];
    fprintf(stderr, "Incoming RFCOMM connection; awaiting invitation authentication\n");
}
- (BOOL)connectTCP {
    int fd = socket(AF_INET, SOCK_STREAM, 0);
    if (fd < 0) return NO;
    int yes = 1;
    setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &yes, sizeof(yes));
    struct sockaddr_in target = {0};
    target.sin_family = AF_INET;
    target.sin_len = sizeof(target);
    target.sin_port = htons((uint16_t)self.port);
    target.sin_addr.s_addr = htonl(INADDR_LOOPBACK);
    if (connect(fd, (struct sockaddr *)&target, sizeof(target)) != 0 ||
        fcntl(fd, F_SETFL, O_NONBLOCK) < 0) {
        close(fd); return NO;
    }
    self.tcp = fd;
    return YES;
}
- (void)rfcommChannelData:(IOBluetoothRFCOMMChannel *)channel
                    data:(void *)dataPointer length:(size_t)length {
    if (channel != self.channel) return;
    const unsigned char *data = dataPointer;
    if (!self.authenticated) {
        NSUInteger needed = self.secret.length - self.auth.length;
        NSUInteger take = MIN(needed, length);
        [self.auth appendBytes:data length:take];
        data += take; length -= take;
        if (self.auth.length != self.secret.length) return;
        // Do not open the game socket before validating the per-lobby token.
        const unsigned char *a = self.auth.bytes, *b = self.secret.bytes;
        unsigned char diff = 0;
        for (NSUInteger i = 0; i < self.secret.length; ++i) diff |= a[i] ^ b[i];
        if (diff) {
            fprintf(stderr, "Rejected invalid invitation\n");
            [self reset:YES]; return;
        }
        if (![self connectTCP]) {
            fprintf(stderr, "Could not connect to local Java server\n");
            [self reset:YES]; return;
        }
        self.authenticated = YES;
        self.deadline = nil;
        unsigned char ack = accepted;
        if ([channel writeSync:&ack length:1] != kIOReturnSuccess) {
            [self reset:YES]; return;
        }
        fprintf(stderr, "Guest authenticated; relaying to Java TCP port %d\n", self.port);
    }
    if (length > bufferLimit - self.pending.length) {
        fprintf(stderr, "RFCOMM receive buffer exceeded\n");
        [self reset:YES]; return;
    }
    [self.pending appendBytes:data length:length];
}
- (void)rfcommChannelClosed:(IOBluetoothRFCOMMChannel *)channel {
    if (channel == self.channel) [self reset:NO];
}
- (void)tick {
    if (!self.channel) return;
    if (!self.authenticated) {
        if ([self.deadline timeIntervalSinceNow] <= 0) [self reset:YES];
        return;
    }
    // Drain queued RFCOMM bytes without blocking the Bluetooth event loop.
    if (self.pending.length) {
        ssize_t n = send(self.tcp, self.pending.bytes, self.pending.length, 0);
        if (n > 0) [self.pending replaceBytesInRange:NSMakeRange(0, (NSUInteger)n)
                                         withBytes:NULL length:0];
        else if (n == 0 || (errno != EAGAIN && errno != EWOULDBLOCK && errno != EINTR)) {
            [self reset:YES]; return;
        }
    }
    // Send no more than one negotiated RFCOMM frame per iteration.
    unsigned char frame[4096];
    UInt16 mtu = [self.channel getMTU];
    if (!mtu) { [self reset:YES]; return; }
    ssize_t n = recv(self.tcp, frame, MIN(sizeof(frame), (size_t)mtu), 0);
    if (n > 0) {
        IOBluetoothRFCOMMChannel *channel = self.channel;
        if ([channel writeSync:frame length:(UInt16)n] != kIOReturnSuccess) {
            fprintf(stderr, "RFCOMM write failed\n"); [self reset:YES];
        }
    } else if (n == 0 || (errno != EAGAIN && errno != EWOULDBLOCK && errno != EINTR)) {
        [self reset:YES];
    }
}
@end

static NSString *validAddress(NSString *address) {
    if (!address) return nil;
    address = [[address stringByReplacingOccurrencesOfString:@"-" withString:@":"] uppercaseString];
    if ([address rangeOfString:@"^([0-9A-F]{2}:){5}[0-9A-F]{2}$"
                       options:NSRegularExpressionSearch].location == NSNotFound ||
        [address isEqualToString:@"00:00:00:00:00:00"]) return nil;
    return address;
}

static NSString *findControllerAddress(id value) {
    if ([value isKindOfClass:[NSDictionary class]]) {
        NSDictionary *dict = value;
        id raw = dict[@"controller_address"];
        if ([raw isKindOfClass:[NSString class]]) {
            NSString *address = validAddress(raw);
            if (address) return address;
        }
        for (id child in dict.allValues) {
            NSString *address = findControllerAddress(child);
            if (address) return address;
        }
    } else if ([value isKindOfClass:[NSArray class]]) {
        for (id child in value) {
            NSString *address = findControllerAddress(child);
            if (address) return address;
        }
    }
    return nil;
}
static NSString *systemProfilerAddress(void) {
    NSTask *task = [NSTask new];
    task.launchPath = @"/usr/sbin/system_profiler";
    task.arguments = @[@"SPBluetoothDataType", @"-json"];
    NSPipe *pipe = [NSPipe pipe];
    task.standardOutput = pipe;
    task.standardError = [NSFileHandle fileHandleWithNullDevice];
    NSError *error = nil;
    if (![task launchAndReturnError:&error]) return nil;
    NSData *data = [[pipe fileHandleForReading] readDataToEndOfFile];
    [task waitUntilExit];
    id root = [NSJSONSerialization JSONObjectWithData:data options:0 error:NULL];
    return findControllerAddress(root);
}

int main(int argc, char **argv) {
    @autoreleasepool {
        if (argc != 4) {
            fprintf(stderr, "Usage: host TCP_PORT TOKEN MAC_OVERRIDE\n"); return 2;
        }
        signal(SIGINT, handleSignal); signal(SIGTERM, handleSignal); signal(SIGPIPE, SIG_IGN);
        int port = atoi(argv[1]);
        NSString *token = [NSString stringWithUTF8String:argv[2]];
        if (port < 1 || port > 65535 || token.length != 32) return 2;
        IOBluetoothHostController *controller = [IOBluetoothHostController defaultController];
        if (!controller) {
            fprintf(stderr, "No Bluetooth Classic controller available; enable Bluetooth and permissions.\n"); return 1;
        }
        NSString *address = validAddress([NSString stringWithUTF8String:argv[3]]);
        if (!address) address = validAddress([controller addressAsString]);
        if (!address) address = systemProfilerAddress();
        if (!address) {
            fprintf(stderr, "Cannot read Bluetooth address. See BLUETOOTH_TEST.md for DEUSTOMURDER_BT_MAC.\n"); return 1;
        }
        // SDP attribute IDs 0x0001, 0x0004, 0x0100; Serial Port service class.
        IOBluetoothSDPServiceRecord *service = nil;
        BluetoothRFCOMMChannelID channelID = 0;
        for (int candidate = 7; candidate <= 30; ++candidate) {
            NSDictionary *definition = @{
                @"1": @[[IOBluetoothSDPUUID uuid16:0x1101]],
                @"4": @[
                    @[[IOBluetoothSDPUUID uuid16:0x0100]],
                    @[[IOBluetoothSDPUUID uuid16:0x0003],
                      @{@"DataElementType":@1, @"DataElementSize":@1,
                        @"DataElementValue":@(candidate)}]
                ],
                @"256": @"DeustoMurder Bluetooth"
            };
            service = [IOBluetoothSDPServiceRecord publishedServiceRecordWithDictionary:definition];
            if (service && [service getRFCOMMChannelID:&channelID] == kIOReturnSuccess &&
                channelID >= 1 && channelID <= 30) break;
            [service removeServiceRecord]; service = nil;
        }
        if (!service) { fprintf(stderr, "SDP/RFCOMM service registration failed.\n"); return 1; }
        Bridge *bridge = [Bridge new];
        bridge.port = port;
        bridge.secret = [token dataUsingEncoding:NSASCIIStringEncoding];
        IOBluetoothUserNotification *notification =
            [IOBluetoothRFCOMMChannel registerForChannelOpenNotifications:bridge
                selector:@selector(opened:channel:) withChannelID:channelID
                direction:kIOBluetoothUserNotificationChannelDirectionIncoming];
        if (!notification) {
            [service removeServiceRecord];
            fprintf(stderr, "Cannot register incoming channel notification.\n"); return 1;
        }
        printf("READY %s %u\n", address.UTF8String, (unsigned int)channelID); fflush(stdout);
        while (!stopping) {
            @autoreleasepool {
                [[NSRunLoop currentRunLoop] runUntilDate:[NSDate dateWithTimeIntervalSinceNow:0.002]];
                [bridge tick];
            }
        }
        [notification unregister];
        [bridge reset:YES];
        [service removeServiceRecord];
        return 0;
    }
}
