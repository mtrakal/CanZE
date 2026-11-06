"""Minimal ELM327 over TCP for smoke tests: AT commands answer OK / version, CAN requests NO DATA."""
import socket
import sys
import threading

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 35000


def handle(conn, addr):
    print("client", addr, flush=True)
    buf = b""
    try:
        while True:
            data = conn.recv(1024)
            if not data:
                break
            buf += data
            while b"\r" in buf:
                line, buf = buf.split(b"\r", 1)
                cmd = line.decode(errors="replace").strip().lower().replace(" ", "")
                if not cmd:
                    continue
                if cmd in ("atz", "atws", "ati"):
                    ans = "ELM327 v1.5"
                elif cmd.startswith("at"):
                    ans = "OK"
                else:
                    ans = "NO DATA"
                conn.sendall((ans + "\r\r>").encode())
    except OSError:
        pass
    finally:
        conn.close()
        print("closed", addr, flush=True)


srv = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
srv.bind(("127.0.0.1", PORT))
srv.listen(4)
print("listening", PORT, flush=True)
while True:
    c, a = srv.accept()
    threading.Thread(target=handle, args=(c, a), daemon=True).start()
