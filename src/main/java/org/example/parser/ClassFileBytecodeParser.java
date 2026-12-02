package org.example.parser;

import java.lang.classfile.*;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.instruction.*;
import java.util.ArrayList;
import java.util.List;

public class ClassFileBytecodeParser implements BytecodeParser {

    @Override
    public RawClass parseClass(byte[] classBytes) {
        ClassModel classModel = ClassFile.of(ClassFile.DebugElementsOption.DROP_DEBUG).parse(classBytes);

        List<RawClass.RawMethod> methods = new ArrayList<>(classModel.methods().size());
        for (MethodModel method : classModel.methods()) {
            boolean hasCode = method.code().isPresent();
            int assignments = 0, branches = 0, conditions = 0;

            if (hasCode) {
                for (CodeElement element : method.code().get()) {
                    switch (element) {
                        case StoreInstruction _ -> ++assignments;
                        case InvokeInstruction _, InvokeDynamicInstruction _ -> ++branches;
                        case BranchInstruction branch
                                when branch.opcode() != Opcode.GOTO && branch.opcode() != Opcode.GOTO_W
                                && branch.opcode() != Opcode.JSR && branch.opcode() != Opcode.JSR_W -> ++conditions;
                        case TableSwitchInstruction _, LookupSwitchInstruction _ -> ++conditions;
                        default -> {
                        }
                    }
                }
            }
            methods.add(new RawClass.RawMethod(
                    method.methodName().stringValue(),
                    method.methodType().stringValue(),
                    method.flags().flagsMask(),
                    hasCode,
                    assignments,
                    branches,
                    conditions
            ));
        }
        return new RawClass(
                classModel.thisClass().asInternalName(),
                classModel.superclass().map(ClassEntry::asInternalName).orElse(null),
                classModel.interfaces().stream().map(ClassEntry::asInternalName).toList(),
                classModel.flags().flagsMask(),
                classModel.fields().size(),
                methods
        );
    }
}
