package org.example.model;

public record AbcMetrics(
        int assignments, // A: ISTORE, LSTORE, FSTORE, DSTORE, ASTORE
        int branches,    // B: INVOKEVIRTUAL, INVOKESTATIC, INVOKESPECIAL, INVOKEINTERFACE, INVOKEDYNAMIC
        int conditions,  // C: IF*, IFNULL, IFNONNULL, TABLESWITCH, LOOKUPSWITCH
        double abc       // sqrt(A^2 + B^2 + C^2)
) {

    public static AbcMetrics of(int assignments, int branches, int conditions) {
        double value = Math.sqrt(
                (double) assignments * assignments
                        + (double) branches * branches
                        + (double) conditions * conditions
        );
        return new AbcMetrics(assignments, branches, conditions, value);
    }
}
