package com.craisinlord.talkbox.smoke;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

public final class LinkageCheck {
    private static final String COMPAT = "com/craisinlord/talkbox/compat/";
    private final Map<String, ZipFile> modClasses = new HashMap<>();
    private final Map<String, Optional<ClassNode>> cache = new HashMap<>();
    private final TreeSet<String> problems = new TreeSet<>();

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: LinkageCheck <compiled classes dir> <mod jar>...");
        }
        LinkageCheck check = new LinkageCheck();
        for (int i = 1; i < args.length; i++) {
            check.index(Path.of(args[i]));
        }
        int checked = check.scan(Path.of(args[0]));
        if (check.problems.isEmpty()) {
            System.out.println("Talkbox linkage: " + checked + " compat classes match the mod jars");
            return;
        }
        System.out.println("Talkbox linkage: " + check.problems.size() + " missing references");
        check.problems.forEach(problem -> System.out.println("  " + problem));
        System.exit(1);
    }

    private void index(Path jar) throws IOException {
        ZipFile zip = new ZipFile(jar.toFile());
        zip.stream()
                .map(ZipEntry::getName)
                .filter(name -> name.endsWith(".class") && !name.startsWith("META-INF/"))
                .forEach(name -> modClasses.putIfAbsent(name.substring(0, name.length() - 6), zip));
    }

    private int scan(Path classes) throws IOException {
        Path compat = classes.resolve(COMPAT);
        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(compat)) {
            walk.filter(path -> path.toString().endsWith(".class")).forEach(files::add);
        }
        for (Path file : files) {
            try (InputStream in = Files.newInputStream(file)) {
                String self = classes.relativize(file).toString().replace('\\', '/');
                new ClassReader(in).accept(new Collector(self.substring(0, self.length() - 6)), ClassReader.SKIP_FRAMES);
            }
        }
        return files.size();
    }

    private boolean external(String owner) {
        return modClasses.containsKey(owner);
    }

    private Optional<ClassNode> node(String name) {
        return cache.computeIfAbsent(name, key -> {
            try (InputStream in = open(key)) {
                if (in == null) {
                    return Optional.empty();
                }
                ClassNode node = new ClassNode();
                new ClassReader(in).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_FRAMES);
                return Optional.of(node);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private InputStream open(String name) throws IOException {
        ZipFile zip = modClasses.get(name);
        if (zip != null) {
            return zip.getInputStream(zip.getEntry(name + ".class"));
        }
        return ClassLoader.getSystemResourceAsStream(name + ".class");
    }

    private boolean hasMethod(String owner, String name, String desc) {
        Optional<ClassNode> found = node(owner);
        if (found.isEmpty()) {
            return false;
        }
        ClassNode node = found.get();
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) {
                return true;
            }
        }
        if (node.superName != null && hasMethod(node.superName, name, desc)) {
            return true;
        }
        for (String face : node.interfaces) {
            if (hasMethod(face, name, desc)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasField(String owner, String name, String desc) {
        Optional<ClassNode> found = node(owner);
        if (found.isEmpty()) {
            return false;
        }
        ClassNode node = found.get();
        for (FieldNode field : node.fields) {
            if (field.name.equals(name) && field.desc.equals(desc)) {
                return true;
            }
        }
        if (node.superName != null && hasField(node.superName, name, desc)) {
            return true;
        }
        for (String face : node.interfaces) {
            if (hasField(face, name, desc)) {
                return true;
            }
        }
        return false;
    }

    private void type(String user, Type type) {
        Type element = type.getSort() == Type.ARRAY ? type.getElementType() : type;
        if (element.getSort() == Type.OBJECT) {
            String name = element.getInternalName();
            if (name.contains("/") && !name.startsWith("java/") && !name.startsWith("com/craisinlord/") && node(name).isEmpty()) {
                problems.add(user + " uses missing class " + name.replace('/', '.'));
            }
        } else if (element.getSort() == Type.METHOD) {
            type(user, element.getReturnType());
            for (Type argument : element.getArgumentTypes()) {
                type(user, argument);
            }
        }
    }

    private void method(String user, String owner, String name, String desc) {
        if (owner.startsWith("[")) {
            return;
        }
        if (external(owner) && !hasMethod(owner, name, desc)) {
            problems.add(user + " calls missing " + owner.replace('/', '.') + "." + name + desc);
        }
        type(user, Type.getMethodType(desc));
    }

    private final class Collector extends ClassVisitor {
        private final String self;

        Collector(String self) {
            super(Opcodes.ASM9);
            this.self = self;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            if (superName != null) {
                type(self, Type.getObjectType(superName));
            }
            for (String face : interfaces) {
                type(self, Type.getObjectType(face));
            }
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            type(self, Type.getMethodType(descriptor));
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public void visitMethodInsn(int opcode, String owner, String methodName, String methodDesc, boolean isInterface) {
                    method(self, owner, methodName, methodDesc);
                }

                @Override
                public void visitFieldInsn(int opcode, String owner, String fieldName, String fieldDesc) {
                    if (external(owner) && !hasField(owner, fieldName, fieldDesc)) {
                        problems.add(self + " reads missing " + owner.replace('/', '.') + "." + fieldName + " " + fieldDesc);
                    }
                    type(self, Type.getType(fieldDesc));
                }

                @Override
                public void visitTypeInsn(int opcode, String typeName) {
                    type(self, Type.getObjectType(typeName));
                }

                @Override
                public void visitLdcInsn(Object value) {
                    if (value instanceof Type constant) {
                        type(self, constant);
                    }
                }

                @Override
                public void visitInvokeDynamicInsn(String dynamicName, String dynamicDesc, Handle bootstrap, Object... arguments) {
                    type(self, Type.getMethodType(dynamicDesc));
                    for (Object argument : arguments) {
                        if (argument instanceof Handle handle && handle.getTag() >= Opcodes.H_INVOKEVIRTUAL) {
                            method(self, handle.getOwner(), handle.getName(), handle.getDesc());
                        } else if (argument instanceof Handle handle) {
                            visitFieldInsn(Opcodes.GETFIELD, handle.getOwner(), handle.getName(), handle.getDesc());
                        } else if (argument instanceof Type constant) {
                            type(self, constant);
                        }
                    }
                }
            };
        }
    }
}
