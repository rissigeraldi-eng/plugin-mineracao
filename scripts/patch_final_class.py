import pathlib, struct
p = pathlib.Path("target/classes/br/com/rael/mineracaodireta/MineracaoDireta.class")
b = bytearray(p.read_bytes())
if b[:4] != b"\xca\xfe\xba\xbe":
    raise SystemExit("Arquivo .class invalido")
n = struct.unpack_from(">H", b, 8)[0]
o = 10
i = 1
while i < n:
    tag = b[o]; o += 1
    if tag == 1:
        length = struct.unpack_from(">H", b, o)[0]; o += 2 + length
    elif tag in (3, 4): o += 4
    elif tag in (5, 6): o += 8; i += 1
    elif tag in (7, 8, 16, 19, 20): o += 2
    elif tag in (9, 10, 11, 12, 17, 18): o += 4
    elif tag == 15: o += 3
    else: raise SystemExit("Tag constant pool desconhecida: %s" % tag)
    i += 1
flags = struct.unpack_from(">H", b, o)[0]
struct.pack_into(">H", b, o, flags & ~0x0010)
p.write_bytes(b)
print("Removido ACC_FINAL da classe base para permitir wrapper de licenca.")
