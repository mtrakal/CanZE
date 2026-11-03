#!/usr/bin/env python3
"""
Expose a serial ELM327 (USB / RDP-redirected COM port) as a WiFi-style TCP dongle, so the real
Java driver can be run against it from a JVM unit test (RealDongleTest) and the traffic is logged.

Usage:
    pip install pyserial
    python serial_tcp_bridge.py COM6                  # listens on 127.0.0.1:35001, 38400 baud
    python serial_tcp_bridge.py COM6 --baud 115200 --port 35001
"""
import argparse
import socket
import threading
import time

import serial


def log(direction, data):
    text = data.decode(errors="replace").replace("\r", "<cr>").replace("\n", "<lf>")
    print(f"{time.strftime('%H:%M:%S')}.{int(time.time() * 1000) % 1000:03d} {direction} {text}", flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("com")
    parser.add_argument("--baud", type=int, default=38400)
    parser.add_argument("--port", type=int, default=35001)
    args = parser.parse_args()

    link = serial.Serial(args.com, args.baud, timeout=0)
    link.dtr = link.rts = True
    server = socket.create_server(("127.0.0.1", args.port))
    print(f"{args.com}@{args.baud} <-> 127.0.0.1:{args.port}", flush=True)

    while True:
        client, _ = server.accept()
        print("client connected", flush=True)
        alive = [True]

        def serial_to_client():
            while alive[0]:
                try:
                    # only read what is buffered: RDP-redirected ports fail a blocking read
                    waiting = link.in_waiting
                    if waiting:
                        data = link.read(waiting)
                        log("<-", data)
                        client.sendall(data)
                    else:
                        time.sleep(0.005)
                except OSError:
                    alive[0] = False

        threading.Thread(target=serial_to_client, daemon=True).start()
        try:
            while True:
                data = client.recv(256)
                if not data:
                    break
                log("->", data)
                link.write(data)
        except OSError:
            pass
        alive[0] = False
        client.close()
        print("client disconnected", flush=True)


if __name__ == "__main__":
    main()
