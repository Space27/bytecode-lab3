package org.example.sample;

public class CoverageSampleTarget {

    public static final int POSITIVE_BRANCH_LINE = 16;
    public static final int NEGATIVE_BRANCH_LINE = 18;
    public static final int UNUSED_METHOD_LINE = 23;

    static void main(String[] args) {
        int value = args.length > 0 ? Integer.parseInt(args[0]) : 5;
        classify(value);
    }

    public static int classify(int x) {
        if (x > 0) {
            return x * 2;
        } else {
            return -x;
        }
    }

    public static int unusedMethod(int a, int b) {
        int sum = a + b;
        return sum * 2;
    }
}
