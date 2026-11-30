import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SCR-PKJ: removes the "selection count must be 1" guard from ButtonConditionEvaluator.evaluateStructureMenu,
 * so a group of workers still evaluates its build menu through the active worker.
 */
public final class PatchStructureMenu {
    private static final String METHOD = "evaluateStructureMenu";
    private static final String DESCRIPTOR =
            "(Lorg/fogofwarlabs/sc4j/scr/client/ui/command/InterfaceSelection;ILorg/fogofwarlabs/sc4j/scr/game/unit/Unit;[IZ)I";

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
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor original = super.visitMethod(access, name, descriptor, signature, exceptions);

                if (!METHOD.equals(name) || !DESCRIPTOR.equals(descriptor)) {
                    return original;
                }

                return new MethodVisitor(Opcodes.ASM9, original) {
                    private int skipped;

                    private boolean skip() {
                        if (this.skipped < 6) {
                            this.skipped++;
                            return true;
                        }

                        return false;
                    }

                    @Override
                    public void visitVarInsn(int opcode, int var) {
                        if (skip()) {
                            return;
                        }

                        super.visitVarInsn(opcode, var);
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                        if (skip()) {
                            return;
                        }

                        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
                    }

                    @Override
                    public void visitInsn(int opcode) {
                        if (skip()) {
                            return;
                        }

                        super.visitInsn(opcode);
                    }

                    @Override
                    public void visitJumpInsn(int opcode, Label label) {
                        if (skip()) {
                            return;
                        }

                        super.visitJumpInsn(opcode, label);
                    }

                    @Override
                    public void visitEnd() {
                        if (this.skipped != 6) {
                            throw new IllegalStateException("Unexpected evaluateStructureMenu prologue: " + this.skipped);
                        }

                        super.visitEnd();
                    }
                };
            }
        };

        reader.accept(visitor, 0);
        Files.write(Path.of(args[1]), writer.toByteArray());
    }

    private PatchStructureMenu() {
    }
}
