package Lab8;

import java.util.*;

public class Task5_LL1Check {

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
    static Set<String> nonTerminals = new LinkedHashSet<>();
    static Set<String> terminals = new LinkedHashSet<>();
    static String startSymbol;
    static Map<String, Set<String>> first = new LinkedHashMap<>();
    static Map<String, Set<String>> follow = new LinkedHashMap<>();

    public static void main(String[] args) {
        useUtf8Output();
        storeGrammar(RULES);
        identifySymbols();
        calculateFirstSets();
        calculateFollowSets();

        printGrammar();
        printSymbols();
        printFirstSets();
        printFollowSets();

        checkLL1();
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

    static void identifySymbols() {
        nonTerminals.addAll(grammar.keySet());               
        startSymbol = grammar.keySet().iterator().next();   
        for (List<List<String>> productions : grammar.values())
            for (List<String> production : productions)
                for (String symbol : production)            
                    if (!nonTerminals.contains(symbol) && !symbol.equals(EPSILON))
                        terminals.add(symbol);
        terminals.add(END);
    }

    static void printSymbols() {
        System.out.println("\n========== SYMBOLS ==========");
        System.out.println("Non-terminals : " + fmt(nonTerminals));
        Set<String> t = new LinkedHashSet<>(terminals);
        t.remove(END);
        System.out.println("Terminals     : " + fmt(t) + "   (plus end marker $)");
        System.out.println("Start symbol  : " + startSymbol);
    }

    static void calculateFirstSets() {
        for (String nt : nonTerminals) first.put(nt, new LinkedHashSet<>());
        boolean changed;
        do {                                   
            changed = false;
            for (String nt : nonTerminals)
                for (List<String> production : grammar.get(nt))
                    if (first.get(nt).addAll(firstOfSequence(production))) changed = true;
        } while (changed);
    }

    /** FIRST of a string of grammar symbols X1 X2 ... Xn */
    static Set<String> firstOfSequence(List<String> sequence) {
        Set<String> result = new LinkedHashSet<>();
        boolean allNullable = true;
        for (String symbol : sequence) {
            if (symbol.equals(EPSILON)) break;               
            if (!nonTerminals.contains(symbol)) {             
                result.add(symbol);
                allNullable = false;
                break;
            }
            Set<String> symbolFirst = first.get(symbol);
            for (String s : symbolFirst) if (!s.equals(EPSILON)) result.add(s);
            if (!symbolFirst.contains(EPSILON)) { allNullable = false; break; }
        }
        if (allNullable) result.add(EPSILON);                 
        return result;
    }

    static void printFirstSets() {
        System.out.println("\n========== FIRST SETS ==========");
        for (String nt : nonTerminals) System.out.println("FIRST(" + nt + ") = " + fmt(first.get(nt)));
    }

    static void calculateFollowSets() {
        for (String nt : nonTerminals) follow.put(nt, new LinkedHashSet<>());
        follow.get(startSymbol).add(END);                      
        boolean changed;
        do {
            changed = false;
            for (String lhs : nonTerminals)
                for (List<String> production : grammar.get(lhs))
                    for (int i = 0; i < production.size(); i++) {
                        String B = production.get(i);
                        if (!nonTerminals.contains(B)) continue;
                        List<String> beta = production.subList(i + 1, production.size());
                        Set<String> firstBeta = firstOfSequence(beta);
                        // rule 2: A -> α B β  =>  FIRST(β) - {ε} is added to FOLLOW(B)
                        for (String s : firstBeta)
                            if (!s.equals(EPSILON) && follow.get(B).add(s)) changed = true;
                        // rule 3: β is empty or can derive ε  =>  FOLLOW(A) is added to FOLLOW(B)
                        if (firstBeta.contains(EPSILON))
                            if (follow.get(B).addAll(follow.get(lhs))) changed = true;
                    }
        } while (changed);
    }

    static void printFollowSets() {
        System.out.println("\n========== FOLLOW SETS ==========");
        for (String nt : nonTerminals) System.out.println("FOLLOW(" + nt + ") = " + fmt(follow.get(nt)));
    }

    static boolean checkLL1() {
        System.out.println("\n========== LL(1) CHECK ==========");
        boolean isLL1 = true;
        for (String nt : nonTerminals) {
            List<List<String>> prods = grammar.get(nt);
            if (prods.size() < 2) {
                System.out.println(nt + " : only one production, no conflict possible");
                continue;
            }
            System.out.println(nt + " : " + prods.size() + " productions");
            for (List<String> p : prods)
                System.out.println("    FIRST(" + rhs(p) + ") = " + fmt(firstOfSequence(p)));

            for (int i = 0; i < prods.size(); i++)
                for (int j = i + 1; j < prods.size(); j++) {
                    List<String> p1 = prods.get(i), p2 = prods.get(j);
                    Set<String> f1 = firstOfSequence(p1), f2 = firstOfSequence(p2);

                    // FIRST/FIRST: both alternatives can start with the same terminal
                    // (or both can derive ε)
                    Set<String> ff = intersect(f1, f2);
                    System.out.println("    FIRST(" + rhs(p1) + ") ∩ FIRST(" + rhs(p2) + ") = " + fmt(ff));
                    if (!ff.isEmpty()) {
                        reportConflict("FIRST/FIRST", nt, p1, p2, ff);
                        isLL1 = false;
                    }

                    // FIRST/FOLLOW: one alternative derives ε and the other starts
                    // with a terminal that can also follow nt
                    if (f1.contains(EPSILON) && checkFirstFollow(nt, p2, p1)) isLL1 = false;
                    if (f2.contains(EPSILON) && checkFirstFollow(nt, p1, p2)) isLL1 = false;
                }
        }
        System.out.println(isLL1 ? "\nGrammar is LL(1)" : "\nGrammar is NOT LL(1)");
        return isLL1;
    }

    /** nullable = the alternative that derives ε; other = the alternative compared with FOLLOW */
    static boolean checkFirstFollow(String nt, List<String> other, List<String> nullable) {
        Set<String> fo = new LinkedHashSet<>(firstOfSequence(other));
        fo.remove(EPSILON);
        Set<String> c = intersect(fo, follow.get(nt));
        System.out.println("    " + EPSILON + " ∈ FIRST(" + rhs(nullable) + ")  =>  FIRST(" + rhs(other)
                + ") ∩ FOLLOW(" + nt + ") = " + fmt(fo) + " ∩ " + fmt(follow.get(nt)) + " = " + fmt(c));
        if (c.isEmpty()) return false;
        reportConflict("FIRST/FOLLOW", nt, other, nullable, c);
        return true;
    }

    static void reportConflict(String type, String nt, List<String> p1, List<String> p2, Set<String> symbols) {
        System.out.println("    *** " + type + " CONFLICT ***");
        System.out.println("        Non-terminal            : " + nt);
        System.out.println("        Conflicting productions : " + prod(nt, p1) + "   and   " + prod(nt, p2));
        System.out.println("        Conflict type           : " + type);
        System.out.println("        Conflicting terminal(s) : " + fmt(symbols));
    }

    static Set<String> intersect(Set<String> a, Set<String> b) {
        Set<String> r = new LinkedHashSet<>(a);
        r.retainAll(b);
        return r;
    }

    static String fmt(Collection<String> s) {
        return s.isEmpty() ? "∅" : "{ " + String.join(", ", s) + " }";
    }

    static String rhs(List<String> p) { return String.join(" ", p); }

    static String prod(String nt, List<String> p) { return nt + " -> " + rhs(p); }
}