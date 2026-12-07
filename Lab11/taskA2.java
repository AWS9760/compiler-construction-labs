import java.util.*;

public class taskA2 {

    static final String END = "$";
    static final String EPS = "\u03B5";      // epsilon
    static final String DOT = "\u2022";      // the dot of an item

    // ---------- Grammar data ----------
    static List<String> lhs = new ArrayList<>();               // head of production i
    static List<List<String>> rhs = new ArrayList<>();         // body of production i
    static Set<String> nonTerminals = new LinkedHashSet<>();   // includes S'
    static Set<String> terminals = new LinkedHashSet<>();      // includes $
    static String startSymbol;

    // addProduction("A") with no body stores an epsilon production
    static void addProduction(String head, String... body) {
        lhs.add(head);
        rhs.add(new ArrayList<>(Arrays.asList(body)));
    }

    // Insert production 0 : S' -> S
    static void augment() {
        lhs.add(0, startSymbol + "'");
        rhs.add(0, new ArrayList<>(List.of(startSymbol)));
    }

    static void identifySymbols() {
        nonTerminals.addAll(lhs);
        for (List<String> body : rhs)
            for (String x : body)
                if (!nonTerminals.contains(x)) terminals.add(x);
        terminals.add(END);
    }

    // Non-terminals (without S') then terminals (without $): order used for states
    static List<String> symbols() {
        List<String> list = new ArrayList<>();
        for (String n : nonTerminals) if (!n.equals(lhs.get(0))) list.add(n);
        for (String t : terminals) if (!t.equals(END)) list.add(t);
        return list;
    }

    static void printGrammar() {
        System.out.println("Non-terminals : " + nonTerminals);
        System.out.println("Terminals     : " + terminals);
        System.out.println("Augmented grammar:");
        for (int i = 0; i < lhs.size(); i++)
            System.out.println("  (" + i + ") " + lhs.get(i) + " -> " + bodyText(rhs.get(i)));
    }

    static String bodyText(List<String> body) {
        return body.isEmpty() ? EPS : String.join(" ", body);
    }

    // ================= Lab grammar :  S -> L = R | R ;  L -> * R | id ;  R -> L =================
    static void createGrammar() {
        startSymbol = "S";
        addProduction("S", "L", "=", "R");     // 1
        addProduction("S", "R");               // 2
        addProduction("L", "*", "R");          // 3
        addProduction("L", "id");              // 4
        addProduction("R", "L");               // 5
    }

    // ================= FIRST and FOLLOW =================
    static Map<String, Set<String>> first = new LinkedHashMap<>();
    static Map<String, Set<String>> follow = new LinkedHashMap<>();
    static Set<String> nullable = new HashSet<>();

    static void computeFirstFollow() {
        for (String n : nonTerminals) {
            first.put(n, new LinkedHashSet<>());
            follow.put(n, new LinkedHashSet<>());
        }
        boolean changed = true;
        while (changed) {                                   // nullable non-terminals
            changed = false;
            for (int i = 0; i < lhs.size(); i++) {
                boolean all = true;
                for (String x : rhs.get(i))
                    if (!nullable.contains(x)) { all = false; break; }
                if (all && nullable.add(lhs.get(i))) changed = true;
            }
        }
        changed = true;
        while (changed) {                                   // FIRST
            changed = false;
            for (int i = 0; i < lhs.size(); i++)
                for (String x : rhs.get(i)) {
                    if (first.get(lhs.get(i)).addAll(firstOf(x))) changed = true;
                    if (!nullable.contains(x)) break;
                }
        }
        follow.get(lhs.get(0)).add(END);                     // FOLLOW(S') = { $ }
        changed = true;
        while (changed) {                                   // FOLLOW (SLR(1) comparison only)
            changed = false;
            for (int i = 0; i < lhs.size(); i++) {
                List<String> body = rhs.get(i);
                for (int j = 0; j < body.size(); j++) {
                    String b = body.get(j);
                    if (!nonTerminals.contains(b)) continue;
                    boolean restNullable = true;
                    for (int k = j + 1; k < body.size(); k++) {
                        if (follow.get(b).addAll(firstOf(body.get(k)))) changed = true;
                        if (!nullable.contains(body.get(k))) { restNullable = false; break; }
                    }
                    if (restNullable && follow.get(b).addAll(follow.get(lhs.get(i)))) changed = true;
                }
            }
        }
    }

    static Set<String> firstOf(String x) {
        return nonTerminals.contains(x) ? first.get(x) : Set.of(x);
    }

    // FIRST(beta a): the lookaheads that closure gives to the new items
    static Set<String> firstOfString(List<String> beta, String a) {
        Set<String> result = new LinkedHashSet<>();
        for (String x : beta) {
            result.addAll(firstOf(x));
            if (!nullable.contains(x)) return result;       // x cannot vanish: stop here
        }
        result.add(a);                                      // the whole of beta can vanish
        return result;
    }

    static void printFirst() {
        System.out.println("\n========== FIRST SETS ==========");
        for (String n : nonTerminals) {
            if (n.equals(lhs.get(0))) continue;
            System.out.println("FIRST(" + n + ") = " + first.get(n));
        }
    }

    static void printFollow() {
        for (String n : nonTerminals)
            if (!n.equals(lhs.get(0))) System.out.println("  FOLLOW(" + n + ") = " + follow.get(n));
    }

    static final Map<String, List<String>> HAND_FIRST = new LinkedHashMap<>();
    static {
        HAND_FIRST.put("S", List.of("*", "id"));
        HAND_FIRST.put("L", List.of("*", "id"));
        HAND_FIRST.put("R", List.of("*", "id"));
    }

    public static void main(String[] args) {
        System.out.println("################ TASK A2 : AUGMENT, SYMBOLS AND FIRST ################");
        createGrammar();
        augment();
        identifySymbols();
        computeFirstFollow();
        printGrammar();

        System.out.println("\nExpected terminals     [=, *, id, $]   -> "
                + (new ArrayList<>(terminals).equals(List.of("=", "*", "id", "$")) ? "OK" : "DIFFERENT"));
        System.out.println("Expected non-terminals [S', S, L, R]   -> "
                + (new LinkedHashSet<>(nonTerminals).equals(new LinkedHashSet<>(List.of("S'", "S", "L", "R"))) ? "OK" : "DIFFERENT"));
        System.out.println("Nullable non-terminals: " + (nullable.isEmpty() ? "none" : nullable));

        printFirst();
        System.out.println("\n========== PROGRAM vs HAND-DERIVED FIRST ==========");
        int diff = 0;
        for (Map.Entry<String, List<String>> e : HAND_FIRST.entrySet()) {
            boolean same = first.get(e.getKey()).equals(new LinkedHashSet<>(e.getValue()));
            if (!same) diff++;
            System.out.println("FIRST(" + e.getKey() + ") : program " + first.get(e.getKey()) + ", hand " + e.getValue()
                    + (same ? "  -> match" : "  -> DIFFERENT"));
        }
        System.out.println(diff == 0 ? "All FIRST sets match the hand-derived sets." : diff + " set(s) differ.");

        System.out.println("\n========== WHY FIRST(S) = FIRST(L) = FIRST(R) ==========");
        for (int i = 1; i < lhs.size(); i++) {
            String x = rhs.get(i).isEmpty() ? EPS : rhs.get(i).get(0);
            System.out.println("  " + lhs.get(i) + " -> " + bodyText(rhs.get(i)) + "  : the body starts with " + x
                    + (nonTerminals.contains(x) ? ", so FIRST(" + lhs.get(i) + ") includes FIRST(" + x + ")"
                                                : ", so " + x + " is in FIRST(" + lhs.get(i) + ")"));
        }
        System.out.println("Only L starts with terminals: L -> * R | id gives FIRST(L) = {*, id}.");
        System.out.println("R -> L gives FIRST(R) = FIRST(L). S -> L = R and S -> R give FIRST(S) = FIRST(L) U FIRST(R) = FIRST(L).");
        System.out.println("No non-terminal is nullable, so nothing else is added: every S and every R string begins with an L,");
        System.out.println("and every L begins with * or id. Hence all three sets are {*, id}.");
    }
}