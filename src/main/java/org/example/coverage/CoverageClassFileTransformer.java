package org.example.coverage;

import lombok.RequiredArgsConstructor;

import java.lang.classfile.*;
import java.lang.classfile.attribute.SourceFileAttribute;
import java.lang.classfile.constantpool.Utf8Entry;
import java.lang.classfile.instruction.LineNumber;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@RequiredArgsConstructor
public class CoverageClassFileTransformer implements ClassFileTransformer {

    private static final ClassDesc UTILS = ClassDesc.of(CoverageUtils.class.getName());
    private static final MethodTypeDesc HIT = MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_int);
    private static final Map<ClassLoader, ClassFile> CLASS_FILES = Collections.synchronizedMap(new WeakHashMap<>());

    private final List<String> includes;

    @Override
    public byte[] transform(
            Module module,
            ClassLoader loader,
            String className,
            Class<?> redefined,
            ProtectionDomain pd,
            byte[] bytes
    ) {
        if (loader == null || className == null || CoverageAgent.isAgentClass(className)
                || className.startsWith("java/") || className.startsWith("jdk/")
                || includes.stream().noneMatch(inc -> matchesInclude(className, inc))) {
            return null;
        }
        try {
            return instrument(className, loader, bytes);
        } catch (Throwable t) {
            System.err.println("Ошибка инструментации " + className + ": " + t.getMessage());
            return null;
        }
    }

    private static byte[] instrument(String className, ClassLoader loader, byte[] bytes) {
        ClassFile classFile = CLASS_FILES.computeIfAbsent(loader, cl -> ClassFile.of(
                ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.ofResourceParsing(cl).cached())
        ));
        ClassModel classModel = classFile.parse(bytes);
        String source = classModel.findAttribute(Attributes.sourceFile())
                .map(SourceFileAttribute::sourceFile)
                .map(Utf8Entry::stringValue)
                .orElse(null);

        AtomicBoolean transformed = new AtomicBoolean(false);
        byte[] result = classFile.transformClass(
                classModel,
                ClassTransform.transformingMethodBodies(CodeTransform.ofStateful(() ->
                        new CoverageCodeTransform(className, source, transformed)))
        );
        return transformed.get() ? result : null;
    }

    private static boolean matchesInclude(String className, String include) {
        return className.equals(include) || className.startsWith(include + "/") || className.startsWith(include + "$");
    }

    @RequiredArgsConstructor
    static final class CoverageCodeTransform implements CodeTransform {

        private final String className;
        private final String source;
        private final AtomicBoolean transformed;

        private int pendingLine = -1;

        @Override
        public void accept(CodeBuilder builder, CodeElement element) {
            if (pendingLine >= 0 && element instanceof Instruction) {
                builder.loadConstant(CoverageUtils.registerProbe(className, source, pendingLine));
                builder.invokestatic(UTILS, "hit", HIT);
                pendingLine = -1;
                transformed.set(true);
            }
            if (element instanceof LineNumber ln) {
                pendingLine = ln.line();
            }
            builder.with(element);
        }
    }
}
