import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SCR-PKJ: at the start of CommandInput.executeButton, tries to place a BUILD_ADDON button at its fixed position and
 * returns Result.COMMAND when that succeeds.
 */
public final class PatchAddonAutoPlace {
    private static final String COMMAND_INPUT = "org/fogofwarlabs/sc4j/scr/client/ui/command/CommandInput";
    private static final String BUTTON_DEFINITION = "org/fogofwarlabs/sc4j/scr/client/ui/command/ButtonDefinition";
    private static final String BUTTON_ACTION = "org/fogofwarlabs/sc4j/scr/client/ui/command/ButtonAction";
    private static final String BUTTON_INPUT = "org/fogofwarlabs/sc4j/scr/game/extension/ScrButtonInput";
    private static final String RESULT = COMMAND_INPUT + "$Result";
    private static final String HELPER = "org/fogofwarlabs/sc4j/scr/client/ui/command/PkjAddonAutoPlace";

    public static void main(String[] args) throws Exception {
        byte[] input = Files.readAllBytes(Path.of(args[0]));
        ClassReader reader = new ClassReader(input);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
            @Override
            protected String getCommonSuperClass(String type1, String type2) {
                return "java/lang/Object";
            }
        };

        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor original = super.visitMethod(access, name, descriptor, signature, exceptions);

                if (!"executeButton".equals(name) ||
                    !("(L" + BUTTON_DEFINITION + ";L" + BUTTON_INPUT + ";Z)L" + RESULT + ";").equals(descriptor)) {
                    return original;
                }

                return new MethodVisitor(Opcodes.ASM9, original) {
                    @Override
                    public void visitCode() {
                        super.visitCode();

                        Label skip = new Label();

                        original.visitVarInsn(Opcodes.ALOAD, 1);
                        original.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BUTTON_DEFINITION, "getAction",
                                                 "()L" + BUTTON_ACTION + ";", false);
                        original.visitFieldInsn(Opcodes.GETSTATIC, BUTTON_ACTION, "BUILD_ADDON",
                                                "L" + BUTTON_ACTION + ";");
                        original.visitJumpInsn(Opcodes.IF_ACMPNE, skip);

                        original.visitVarInsn(Opcodes.ALOAD, 0);
                        original.visitVarInsn(Opcodes.ALOAD, 1);
                        original.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BUTTON_DEFINITION, "getActionValue", "()I", false);
                        original.visitMethodInsn(Opcodes.INVOKESTATIC, HELPER, "tryPlace",
                                                 "(L" + COMMAND_INPUT + ";I)Z", false);
                        original.visitJumpInsn(Opcodes.IFEQ, skip);

                        original.visitFieldInsn(Opcodes.GETSTATIC, RESULT, "COMMAND", "L" + RESULT + ";");
                        original.visitInsn(Opcodes.ARETURN);
                        original.visitLabel(skip);
                    }
                };
            }
        };

        reader.accept(visitor, 0);
        Files.write(Path.of(args[1]), writer.toByteArray());
    }

    private PatchAddonAutoPlace() {
    }
}
