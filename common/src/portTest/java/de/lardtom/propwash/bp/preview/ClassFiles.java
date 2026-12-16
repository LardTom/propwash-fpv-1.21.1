package de.lardtom.propwash.bp.preview;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

final class ClassFiles {
    static final int UTF8 = 1;
    static final int CLASS = 7;
    static final int STRING = 8;
    static final int FIELD_REF = 9;
    static final int METHOD_REF = 10;
    static final int INTERFACE_METHOD_REF = 11;

    private ClassFiles() {
    }

    static Model parse(byte[] bytes) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != 0xCAFEBABE) {
                throw new IllegalArgumentException("keine Klassendatei");
            }
            in.readUnsignedShort();
            in.readUnsignedShort();
            int count = in.readUnsignedShort();
            int[] tags = new int[count];
            Object[] values = new Object[count];
            for (int i = 1; i < count; i++) {
                int tag = in.readUnsignedByte();
                tags[i] = tag;
                switch (tag) {
                    case UTF8 -> values[i] = in.readUTF();
                    case 3, 4 -> values[i] = in.readInt();
                    case 5, 6 -> {
                        values[i] = in.readLong();
                        i++;
                    }
                    case CLASS, STRING, 16, 19, 20 -> values[i] = new int[]{in.readUnsignedShort()};
                    case FIELD_REF, METHOD_REF, INTERFACE_METHOD_REF, 12, 17, 18 -> values[i] = new int[]{in.readUnsignedShort(), in.readUnsignedShort()};
                    case 15 -> values[i] = new int[]{in.readUnsignedByte(), in.readUnsignedShort()};
                    default -> throw new IllegalArgumentException("unbekannter Eintrag " + tag);
                }
            }
            Pool pool = new Pool(tags, values);
            in.readUnsignedShort();
            String name = pool.className(in.readUnsignedShort());
            in.readUnsignedShort();
            int interfaces = in.readUnsignedShort();
            for (int i = 0; i < interfaces; i++) {
                in.readUnsignedShort();
            }
            List<Member> fields = members(in, pool);
            List<Member> methods = members(in, pool);
            return new Model(name, pool, fields, methods);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Member> members(DataInputStream in, Pool pool) throws IOException {
        int count = in.readUnsignedShort();
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int flags = in.readUnsignedShort();
            String name = pool.utf8(in.readUnsignedShort());
            String descriptor = pool.utf8(in.readUnsignedShort());
            boolean constant = false;
            byte[] code = null;
            int attributes = in.readUnsignedShort();
            for (int a = 0; a < attributes; a++) {
                String attribute = pool.utf8(in.readUnsignedShort());
                byte[] body = new byte[in.readInt()];
                in.readFully(body);
                if (attribute.equals("ConstantValue")) {
                    constant = true;
                } else if (attribute.equals("Code")) {
                    int length = (body[4] & 0xFF) << 24 | (body[5] & 0xFF) << 16 | (body[6] & 0xFF) << 8 | body[7] & 0xFF;
                    code = new byte[length];
                    System.arraycopy(body, 8, code, 0, length);
                }
            }
            members.add(new Member(flags, name, descriptor, constant, code));
        }
        return members;
    }

    static List<String> calls(Model model, Member method) {
        List<String> calls = new ArrayList<>();
        byte[] code = method.code();
        if (code == null) {
            return calls;
        }
        int pc = 0;
        while (pc < code.length) {
            int op = code[pc] & 0xFF;
            if (op >= 178 && op <= 185) {
                int index = (code[pc + 1] & 0xFF) << 8 | code[pc + 2] & 0xFF;
                String[] ref = model.pool().memberRef(index);
                calls.add(ref[0] + (op <= 181 ? "#" : ".") + ref[1]);
            } else if (op == 186) {
                calls.add("invokedynamic");
            }
            pc += length(code, pc);
        }
        return calls;
    }

    private static int length(byte[] code, int pc) {
        int op = code[pc] & 0xFF;
        return switch (op) {
            case 16, 18, 21, 22, 23, 24, 25, 54, 55, 56, 57, 58, 169, 188 -> 2;
            case 17, 19, 20, 132, 153, 154, 155, 156, 157, 158, 159, 160, 161, 162, 163, 164, 165, 166, 167, 168, 178, 179, 180, 181,
                 182, 183, 184, 187, 189, 192, 193, 198, 199 -> 3;
            case 197 -> 4;
            case 185, 186, 200, 201 -> 5;
            case 196 -> (code[pc + 1] & 0xFF) == 132 ? 6 : 4;
            case 170 -> {
                int base = pc + 1 + (3 - pc % 4);
                int low = readInt(code, base + 4);
                int high = readInt(code, base + 8);
                yield base + 12 + 4 * (high - low + 1) - pc;
            }
            case 171 -> {
                int base = pc + 1 + (3 - pc % 4);
                int pairs = readInt(code, base + 4);
                yield base + 8 + 8 * pairs - pc;
            }
            default -> 1;
        };
    }

    private static int readInt(byte[] code, int at) {
        return (code[at] & 0xFF) << 24 | (code[at + 1] & 0xFF) << 16 | (code[at + 2] & 0xFF) << 8 | code[at + 3] & 0xFF;
    }

    record Model(String name, Pool pool, List<Member> fields, List<Member> methods) {
        Member method(String methodName) {
            List<Member> found = this.methods.stream().filter(method -> method.name().equals(methodName)).toList();
            if (found.size() != 1) {
                throw new AssertionError("Methode " + methodName + " in " + this.name + ": " + found.size() + "-mal");
            }
            return found.getFirst();
        }
    }

    record Member(int flags, String name, String descriptor, boolean constant, byte[] code) {
        boolean isStatic() {
            return (this.flags & 0x0008) != 0;
        }

        boolean isFinal() {
            return (this.flags & 0x0010) != 0;
        }
    }

    record Pool(int[] tags, Object[] values) {
        String utf8(int index) {
            return (String) this.values[index];
        }

        String className(int index) {
            return utf8(((int[]) this.values[index])[0]);
        }

        String[] memberRef(int index) {
            int[] ref = (int[]) this.values[index];
            int[] nameAndType = (int[]) this.values[ref[1]];
            return new String[]{className(ref[0]), utf8(nameAndType[0]), utf8(nameAndType[1])};
        }

        List<String> classes() {
            List<String> out = new ArrayList<>();
            for (int i = 1; i < this.tags.length; i++) {
                if (this.tags[i] == CLASS) {
                    out.add(className(i));
                }
            }
            return out;
        }

        List<String[]> memberRefs() {
            List<String[]> out = new ArrayList<>();
            for (int i = 1; i < this.tags.length; i++) {
                if (this.tags[i] == FIELD_REF || this.tags[i] == METHOD_REF || this.tags[i] == INTERFACE_METHOD_REF) {
                    out.add(memberRef(i));
                }
            }
            return out;
        }

        List<String> texts() {
            List<String> out = new ArrayList<>();
            for (int i = 1; i < this.tags.length; i++) {
                if (this.tags[i] == UTF8) {
                    out.add(utf8(i));
                }
            }
            return out;
        }
    }
}
