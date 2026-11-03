#!/usr/bin/env python3
"""
ELM327 capability probe. Sends the CanZE init sequence (and the fallbacks the app uses) to a
dongle and prints which commands it supports. Works without a car for the AT commands, but most
dongles power the ELM chip from the OBD port (12 V), so a USB cable on a PC may stay silent.

Usage:
    pip install pyserial
    python elm_probe.py COM5                # USB / Bluetooth SPP COM port, baud auto-detect
    python elm_probe.py COM5 --baud 38400
    python elm_probe.py 192.168.0.10:35000  # WiFi dongle

Send the output to whoever is debugging the CanZE ELM327 driver.
"""
import argparse
import socket
import sys
import time

BAUD_RATES = [38400, 115200, 9600, 57600, 230400, 500000]

COMMANDS = [
    # (command, what CanZE needs it for)
    ("atz", "reset"),
    ("ati", "version"),
    ("at@1", "device description"),
    ("ate0", "echo off (optional)"),
    ("ats0", "spaces off (optional)"),
    ("ath0", "headers off (optional)"),
    ("atl0", "linefeeds off (optional)"),
    ("atal", "allow long messages (optional)"),
    ("atcaf0", "raw ISO-TP frames (REQUIRED)"),
    ("atfcsh77b", "custom flow control header (multi frame from Renault ECUs)"),
    ("atfcsd300000", "custom flow control data"),
    ("atfcsm1", "custom flow control mode"),
    ("atsp6", "CAN 11 bit 500k (REQUIRED)"),
    ("atsh7e4", "set header"),
    ("atcra7ec", "receive filter (fallback: atcf/atcm)"),
    ("atar", "clear receive filter"),
    ("atcf7ec", "filter fallback"),
    ("atcm7ff", "mask fallback"),
    ("atsp7", "CAN 29 bit 500k (ZE50)"),
    ("atcp18", "29 bit priority (ZE50, optional)"),
    ("atsp6", "back to 11 bit"),
]


class Serial:
    def __init__(self, port, baud):
        import serial  # pyserial
        self.s = serial.Serial(port, baud, timeout=0.05)
        self.s.dtr = True
        self.s.rts = True

    def write(self, data):
        self.s.write(data)

    def read(self):
        # read only what is buffered: redirected ports (RDP) fail a blocking read with "end of file"
        try:
            waiting = self.s.in_waiting
            return self.s.read(waiting) if waiting else b""
        except Exception:
            return b""

    def set_baud(self, baud):
        self.s.baudrate = baud


class Tcp:
    def __init__(self, address):
        host, _, port = address.partition(":")
        self.s = socket.create_connection((host, int(port or 35000)), timeout=5)
        self.s.settimeout(0.05)

    def write(self, data):
        self.s.sendall(data)

    def read(self):
        try:
            return self.s.recv(256)
        except socket.timeout:
            return b""


def send(link, command, timeout=3.0):
    link.read()  # flush
    link.write((command + "\r").encode())
    answer = b""
    end = time.time() + timeout
    while time.time() < end:
        chunk = link.read()
        if chunk:
            answer += chunk
            if b">" in answer:
                break
    return answer.decode(errors="replace")


def detect_baud(link):
    for baud in BAUD_RATES:
        link.set_baud(baud)
        time.sleep(0.05)
        # generous timeout: redirected ports (RDP, network serial) add latency
        if ">" in send(link, "", timeout=1.5):
            return baud
    return None


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("target", help="COM port (COM5, /dev/ttyUSB0) or host:port for WiFi")
    parser.add_argument("--baud", type=int)
    args = parser.parse_args()

    if ":" in args.target and not args.target.upper().startswith("COM"):
        link = Tcp(args.target)
    else:
        link = Serial(args.target, args.baud or BAUD_RATES[0])
        if not args.baud:
            baud = detect_baud(link)
            if baud is None:
                print("No ELM prompt at any baud rate. Is the dongle powered (12 V from the OBD port)?")
                sys.exit(1)
            print(f"baud rate: {baud}")

    for command, purpose in COMMANDS:
        answer = send(link, command)
        shown = answer.replace("\r", "<cr>").replace("\n", "<lf>")
        upper = answer.upper()
        if "OK" in upper:
            verdict = "OK"
        elif "?" in answer:
            verdict = "UNSUPPORTED"
        elif not answer.strip():
            verdict = "NO ANSWER"
        else:
            verdict = "ANSWER"
        print(f"{command:14} {verdict:12} {purpose:55} [{shown}]")


if __name__ == "__main__":
    main()
