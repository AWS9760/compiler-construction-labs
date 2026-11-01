package Lab8;

import java.util.*;


public class Task1_StoreGrammar {

    static final String EPSILON = "ε";   // ε
    static final String END = "$";

    // ε is written as ε so the file compiles correctly on any system encoding
    static final String[] RULES = {
        "S  -> A S'",
        "S' -> - A S' | ε",
        "A  -> B A'",
        "A' -> / B A' | ε",
        "B  -> ( S ) | num"
    };

    static Map<String, List<List<String>>> grammar = new LinkedHashMap<>();

    public static void main(String[] args) {
        useUtf8Output();
        storeGrammar(RULES);

        printGrammar();

        System.out.println("\nStored as Map<String, List<List<String>>> "
                + "(LHS -> list of alternatives, each a list of symbols):");
        for (String lhs : grammar.keySet()) System.out.println("  " + lhs + " = " + grammar.get(lhs));
    }

    /** Print ε, ∩, ∅ correctly (on Windows cmd also run: chcp 65001) */
    static void useUtf8Output() {
        System.setOut(new java.io.PrintStream(
                new java.io.FileOutputStream(java.io.FileDescriptor.out), true,
                java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Each rule "A -> x y | z" becomes grammar[A] = [[x, y], [z]] */
    static void storeGrammar(String[] rules) {
        for (String rule : rules) {
            String[] sides = rule.split("->");
            String lhs = sides[0].trim();
            for (String alternative : sides[1].split("\\|")) {
                List<String> rhs = new ArrayList<>(Arrays.asList(alternative.trim().split("\\s+")));
                if (rhs.size() == 1 && isEpsilon(rhs.get(0))) rhs = new ArrayList<>(List.of(EPSILON));
                List<List<String>> alts = grammar.computeIfAbsent(lhs, k -> new ArrayList<>());
                if (!alts.contains(rhs)) alts.add(rhs);       
            }
        }
    }

    static boolean isEpsilon(String s) {
        return s.equals(EPSILON) || s.equalsIgnoreCase("eps") || s.equalsIgnoreCase("epsilon") || s.equals("#");
    }

    static void printGrammar() {
        System.out.println("========== GRAMMAR ==========");
        for (String nt : grammar.keySet()) {
            List<String> alts = new ArrayList<>();
            for (List<String> p : grammar.get(nt)) alts.add(rhs(p));
            System.out.println(nt + " -> " + String.join(" | ", alts));
        }
    }

    static String fmt(Collection<String> s) {
        return s.isEmpty() ? "∅" : "{ " + String.join(", ", s) + " }";
    }

    static String rhs(List<String> p) { return String.join(" ", p); }

    static String prod(String nt, List<String> p) { return nt + " -> " + rhs(p); }
}