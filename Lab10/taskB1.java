import java.util.*;

public class taskB1 {

    static final String EPSILON = "ε";
    static final String END = "$";

    // ---------- Grammar data ----------
    static class Production {
        final int no;                 // production number (0 = augmented)
        final String lhs;
        final List<String> rhs;       // empty list = epsilon
        Production(int no, String lhs, List<String> rhs) {
            this.no = no; this.lhs = lhs; this.rhs = rhs;
        }
        public String toString() {
            return lhs + " -> " + (rhs.isEmpty() ? EPSILON : String.join(" ", rhs));
        }
    }

    static List<Production> productions = new ArrayList<>();      // index = production number
    static Set<String> nonTerminals = new LinkedHashSet<>();
    static Set<String> terminals = new LinkedHashSet<>();         // includes $
    static String startSymbol;

    // addProduction("A", "b", "A") stores A -> b A ;  addProduction("A") stores A -> epsilon
    static void addProduction(String lhs, String... body) {
        nonTerminals.add(lhs);
        productions.add(new Production(productions.size() + 1, lhs, Arrays.asList(body)));
    }

    // Production 0 is S' -> S (added automatically). Terminals = every body symbol that is not a non-terminal.
    static void augmentAndIdentifySymbols() {
        List<Production> user = new ArrayList<>(productions);
        productions.clear();
        String aug = startSymbol + "'";
        productions.add(new Production(0, aug, Arrays.asList(startSymbol)));
        productions.addAll(user);
        nonTerminals.add(aug);
        for (Production p : productions)
            for (String s : p.rhs)
                if (!nonTerminals.contains(s)) terminals.add(s);
        terminals.add(END);
    }

    static void printGrammar() {
        System.out.println("Start symbol : " + startSymbol
                + "   (augmented start: " + productions.get(0).lhs + ")");
        System.out.println("Non-terminals: " + nonTerminals);
        System.out.println("Terminals    : " + terminals);
        System.out.println("\n========== AUGMENTED GRAMMAR ==========");
        for (Production p : productions) System.out.println(p.no + ".  " + p);
    }

    // ================= Grammar G2 (Activity B) =================
    //   S -> S - T | T      T -> T / F | F      F -> ( S ) | num
    static void createGrammarG2() {
        startSymbol = "S";
        addProduction("S", "S", "-", "T");    // 1
        addProduction("S", "T");              // 2
        addProduction("T", "T", "/", "F");    // 3
        addProduction("T", "F");              // 4
        addProduction("F", "(", "S", ")");    // 5
        addProduction("F", "num");            // 6
    }

    // ================= FIRST and FOLLOW (Lab 7, needed for SLR(1)) =================
    static Map<String, Set<String>> first = new LinkedHashMap<>();
    static Map<String, Set<String>> follow = new LinkedHashMap<>();

    static Set<String> firstOfSequence(List<String> seq) {
        Set<String> result = new LinkedHashSet<>();
        boolean allNullable = true;
        for (String s : seq) {
            if (!nonTerminals.contains(s)) { result.add(s); allNullable = false; break; }
            for (String t : first.get(s)) if (!t.equals(EPSILON)) result.add(t);
            if (!first.get(s).contains(EPSILON)) { allNullable = false; break; }
        }
        if (allNullable) result.add(EPSILON);
        return result;
    }

    static void computeFirst() {
        for (String nt : nonTerminals) first.put(nt, new LinkedHashSet<>());
        boolean changed;
        do {
            changed = false;
            for (Production p : productions)
                if (first.get(p.lhs).addAll(firstOfSequence(p.rhs))) changed = true;
        } while (changed);
    }

    static void computeFollow() {
        for (String nt : nonTerminals) follow.put(nt, new LinkedHashSet<>());
        follow.get(productions.get(0).lhs).add(END);
        boolean changed;
        do {
            changed = false;
            for (Production p : productions)
                for (int i = 0; i < p.rhs.size(); i++) {
                    String b = p.rhs.get(i);
                    if (!nonTerminals.contains(b)) continue;
                    Set<String> fb = firstOfSequence(p.rhs.subList(i + 1, p.rhs.size()));
                    for (String t : fb)
                        if (!t.equals(EPSILON) && follow.get(b).add(t)) changed = true;
                    if (fb.contains(EPSILON) && follow.get(b).addAll(follow.get(p.lhs)))
                        changed = true;
                }
        } while (changed);
    }

    static void printFirstFollow() {
        System.out.println("\n========== FIRST / FOLLOW ==========");
        for (String nt : nonTerminals)
            System.out.printf("FIRST(%s) = %-16s FOLLOW(%s) = %s%n", nt, first.get(nt), nt, follow.get(nt));
    }

    // Explains WHY terminal t is in FOLLOW(X), following the FOLLOW rules backwards
    static String followReason(String X, String t, Set<String> seen) {
        if (!seen.add(X)) return null;
        if (X.equals(productions.get(0).lhs) && t.equals(END))
            return "$ is in FOLLOW(" + X + ") because " + X + " is the augmented start symbol";
        for (Production p : productions)
            for (int i = 0; i < p.rhs.size(); i++) {
                if (!p.rhs.get(i).equals(X)) continue;
                Set<String> fb = firstOfSequence(p.rhs.subList(i + 1, p.rhs.size()));
                if (fb.contains(t))
                    return t + " is in FOLLOW(" + X + ") because of " + p + "  ('" + t + "' can come right after " + X + ")";
                if (fb.contains(EPSILON) && !p.lhs.equals(X) && follow.get(p.lhs).contains(t)) {
                    String inner = followReason(p.lhs, t, seen);
                    if (inner != null)
                        return inner + "\n        then FOLLOW(" + X + ") includes FOLLOW(" + p.lhs + ") because of "
                                + p + "  (" + X + " is at the end of the body)";
                }
            }
        return null;
    }

    static final Map<String, List<String>> HAND_FIRST = new LinkedHashMap<>();
    static final Map<String, List<String>> HAND_FOLLOW = new LinkedHashMap<>();
    static {
        HAND_FIRST.put("S'", List.of("(", "num"));   HAND_FOLLOW.put("S'", List.of("$"));
        HAND_FIRST.put("S",  List.of("(", "num"));   HAND_FOLLOW.put("S",  List.of("$", "-", ")"));
        HAND_FIRST.put("T",  List.of("(", "num"));   HAND_FOLLOW.put("T",  List.of("$", "-", ")", "/"));
        HAND_FIRST.put("F",  List.of("(", "num"));   HAND_FOLLOW.put("F",  List.of("$", "-", ")", "/"));
    }

    public static void main(String[] args) {
        System.out.println("################ TASK B1 : FIRST AND FOLLOW (G2) ################");
        createGrammarG2();
        augmentAndIdentifySymbols();
        printGrammar();
        computeFirst();
        computeFollow();
        printFirstFollow();

        System.out.println("\n========== PROGRAM vs HAND-COMPUTED SETS ==========");
        int diff = 0;
        for (String nt : nonTerminals) {
            boolean f1 = first.get(nt).equals(new LinkedHashSet<>(HAND_FIRST.get(nt)));
            boolean f2 = follow.get(nt).equals(new LinkedHashSet<>(HAND_FOLLOW.get(nt)));
            if (!f1) diff++;
            if (!f2) diff++;
            System.out.printf("%-3s FIRST %-9s FOLLOW %s%n", nt, f1 ? "matches" : "DIFFERS (hand " + HAND_FIRST.get(nt) + ")",
                    f2 ? "matches" : "DIFFERS (hand " + HAND_FOLLOW.get(nt) + ")");
        }
        System.out.println(diff == 0 ? "All FIRST and FOLLOW sets match the hand-computed sets." : diff + " set(s) differ.");

        System.out.println("\n========== WHY EACH TERMINAL IS IN FOLLOW ==========");
        for (String nt : nonTerminals) {
            System.out.println("FOLLOW(" + nt + ") = " + follow.get(nt));
            for (String t : follow.get(nt))
                System.out.println("  " + followReason(nt, t, new HashSet<>()));
        }
    }
}