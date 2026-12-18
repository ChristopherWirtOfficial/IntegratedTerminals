import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Writes a copy of one class from a jar with all of its methods made public, for the compiler only.
 * The mod opens up a few game methods when the game loads (META-INF/accesstransformer.cfg in its jar);
 * the build without Gradle has to do the same for javac, or source that calls them does not compile.
 * The copy is never put in the mod jar.
 *
 *   java OpenUp <jar> <class/with/slashes> <output dir>
 */
public class OpenUp {
    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            byte[] in;
            try (InputStream stream = jar.getInputStream(jar.getEntry(args[1] + ".class"))) {
                in = stream.readAllBytes();
            }
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9, writer) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    int open = (access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC;
                    return super.visitMethod(open, name, descriptor, signature, exceptions);
                }
            }, 0);
            Path out = Path.of(args[2], args[1] + ".class");
            Files.createDirectories(out.getParent());
            Files.write(out, writer.toByteArray());
        }
    }
}
