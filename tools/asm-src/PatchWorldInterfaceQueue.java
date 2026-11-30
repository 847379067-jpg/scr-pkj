import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SCR-PKJ: remembers whether the last left press held Shift and routes building placement through PkjQueueBuild, which
 * adds the queue bit to the build command and keeps the placement mode open.
 */
public final class PatchWorldInterfaceQueue {
    private static final String WORLD_INTERFACE = "org/fogofwarlabs/sc4j/scr/client/ui/input/WorldInterface";
    private static final String COMMAND_INPUT = "org/fogofwarlabs/sc4j/scr/client/ui/command/CommandInput";
    private static final String PLACEMENT_PREVIEW = "org/fogofwarlabs/sc4j/scr/client/ui/input/PlacementPreview";
    private static final String RESULT = COMMAND_INPUT + "$Result";

    public static void main(String[] args) throws Exception {
        ClassReader reader = new ClassReader(Files.readAllBytes(Path.of(args[0])));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
            @Override
            protected String getCommonSuperClass(String type1, String type2) {
                return "java/lang/Object";
            }
        };

        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public void visitEnd() {
                FieldVisitor field = super.visitField(Opcodes.ACC_PRIVATE, "pkjQueued", "Z", null, null);
                field.visitEnd();
                super.visitEnd();
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor original = super.visitMethod(access, name, descriptor, signature, exceptions);

                if ("handleLeftPress".equals(name) && ("(IIZ)L" + RESULT + ";").equals(descriptor)) {
                    return new MethodVisitor(Opcodes.ASM9, original) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            original.visitVarInsn(Opcodes.ALOAD, 0);
                            original.visitVarInsn(Opcodes.ILOAD, 3);
                            original.visitFieldInsn(Opcodes.PUTFIELD, WORLD_INTERFACE, "pkjQueued", "Z");
                        }
                    };
                }

                if ("clickPlacement".equals(name) &&
                    ("(Lorg/fogofwarlabs/sc4j/engine/client/command/CommandTarget;)L" + RESULT + ";").equals(descriptor)) {
                    return new MethodVisitor(Opcodes.ASM9, original) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                            if (opcode == Opcodes.INVOKEVIRTUAL &&
                                COMMAND_INPUT.equals(owner) &&
                                "clickPlacement".equals(name) &&
                                ("(II)L" + RESULT + ";").equals(descriptor)) {
                                original.visitVarInsn(Opcodes.ALOAD, 0);
                                original.visitFieldInsn(Opcodes.GETFIELD, WORLD_INTERFACE, "pkjQueued", "Z");
                                original.visitVarInsn(Opcodes.ALOAD, 0);
                                original.visitFieldInsn(Opcodes.GETFIELD, WORLD_INTERFACE, "placement",
                                                        "L" + PLACEMENT_PREVIEW + ";");
                                original.visitMethodInsn(Opcodes.INVOKESTATIC,
                                                         "org/fogofwarlabs/sc4j/scr/client/ui/command/PkjQueueBuild",
                                                         "click",
                                                         "(L" + COMMAND_INPUT + ";IIZL" + PLACEMENT_PREVIEW + ";)L" + RESULT + ";",
                                                         false);
                                return;
                            }

                            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
                        }
                    };
                }

                return original;
            }
        };

        reader.accept(visitor, 0);
        Files.write(Path.of(args[1]), writer.toByteArray());
    }

    private PatchWorldInterfaceQueue() {
    }
}
