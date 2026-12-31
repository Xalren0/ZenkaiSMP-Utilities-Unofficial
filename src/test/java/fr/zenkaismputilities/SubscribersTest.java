package fr.zenkaismputilities;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import fr.zenkaismputilities.core.UpdateNotice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Forge names the class it generates for a subscribed method after the package, the short class name, the method and the event. Two
 * nested classes with the same short name in one package are then confused: a key is registered twice, and the game no longer starts the
 * second time.
 */
public class SubscribersTest {
    @Test
    public void everySubscribedMethodHasItsOwnName() throws Exception {
        Path classes = Path.of(UpdateNotice.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Map<String, String> seen = new HashMap<>();
        List<Path> files;
        try (Stream<Path> found = Files.walk(classes)) {
            files = found.filter(file -> file.toString().endsWith(".class")).toList();
        }
        for (Path file : files) read(file, seen);
        assertFalse(seen.isEmpty());
    }

    private static void read(Path file, Map<String, String> seen) throws IOException {
        new ClassReader(Files.readAllBytes(file)).accept(new ClassVisitor(Opcodes.ASM9) {
            private String type;

            @Override
            public void visit(int version, int access, String name, String signature, String parent, String[] interfaces) {
                type = name;
            }

            @Override
            public MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String annotation, boolean visible) {
                        if (!annotation.endsWith("/SubscribeEvent;")) return null;
                        String space = type.substring(0, type.lastIndexOf('/')), name = type.substring(space.length() + 1);
                        String key = space + ' ' + name.substring(name.lastIndexOf('$') + 1) + ' ' + method + descriptor;
                        assertNull(key + " is also in " + seen.get(key), seen.put(key, type));
                        return null;
                    }
                };
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }
}
