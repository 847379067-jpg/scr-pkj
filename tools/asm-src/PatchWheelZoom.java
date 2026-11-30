import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Makes the SC4J mouse-wheel zoom default to on: isWheelZoom() returns true unless /zoom off stored FALSE.
 */
public final class PatchWheelZoom {
    private static final String OWNER = "org/fogofwarlabs/sc4j/scr/client/GameClientState";

    public static void main(String[] args) throws Exception {
        byte[] input = Files.readAllBytes(Path.of(args[0]));
        ClassReader reader = new ClassReader(input);
        ClassWriter writer = new ClassWriter(0);

        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor original = super.visitMethod(access, name, descriptor, signature, exceptions);

                if (!"isWheelZoom".equals(name) || !"()Z".equals(descriptor)) {
                    return original;
                }

                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitEnd() {
                        original.visitCode();
                        // return !Boolean.FALSE.equals(this.wheelZoom)
                        original.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/Boolean", "FALSE", "Ljava/lang/Boolean;");
                        original.visitVarInsn(Opcodes.ALOAD, 0);
                        original.visitFieldInsn(Opcodes.GETFIELD, OWNER, "wheelZoom", "Ljava/lang/Boolean;");
                        original.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "equals", "(Ljava/lang/Object;)Z", false);
                        original.visitInsn(Opcodes.ICONST_1);
                        original.visitInsn(Opcodes.IXOR);
                        original.visitInsn(Opcodes.IRETURN);
                        original.visitMaxs(2, 1);
                        original.visitEnd();
                    }
                };
            }
        };

        reader.accept(visitor, 0);
        Files.write(Path.of(args[1]), writer.toByteArray());
    }

    private PatchWheelZoom() {
    }
}
