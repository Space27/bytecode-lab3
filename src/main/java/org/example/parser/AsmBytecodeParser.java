package org.example.parser;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;

public class AsmBytecodeParser implements BytecodeParser {

    @Override
    public RawClass parseClass(byte[] classBytes) {
        ClassNode classNode = new ClassNode();
        ClassReader classReader = new ClassReader(classBytes);
        classReader.accept(classNode, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

        List<RawClass.RawMethod> methods = new ArrayList<>(classNode.methods.size());
        for (MethodNode methodNode : classNode.methods) {
            int assignments = 0, branches = 0, conditions = 0;
            boolean hasCode = methodNode.instructions != null && methodNode.instructions.size() > 0;
            AbstractInsnNode firstInsn = hasCode ? methodNode.instructions.getFirst() : null;
            for (AbstractInsnNode insn = firstInsn; insn != null; insn = insn.getNext()) {
                int op = insn.getOpcode();
                if (op >= Opcodes.ISTORE && op <= Opcodes.ASTORE) {
                    ++assignments;
                } else if (op >= Opcodes.INVOKEVIRTUAL && op <= Opcodes.INVOKEDYNAMIC) {
                    ++branches;
                } else if ((op >= Opcodes.IFEQ && op <= Opcodes.IF_ACMPNE) || op == Opcodes.IFNULL || op == Opcodes.IFNONNULL
                        || op == Opcodes.TABLESWITCH || op == Opcodes.LOOKUPSWITCH) {
                    ++conditions;
                }
            }
            methods.add(new RawClass.RawMethod(
                    methodNode.name,
                    methodNode.desc,
                    methodNode.access & 0xFFFF,
                    hasCode,
                    assignments,
                    branches,
                    conditions
            ));
        }
        return new RawClass(
                classNode.name,
                classNode.superName,
                List.copyOf(classNode.interfaces),
                classNode.access & 0xFFFF,
                classNode.fields.size(),
                methods
        );
    }
}
