import java.util.*;

public class taskA2 {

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

    // ================= Grammar G1 (Activity A) =================
    //   S -> d A | a B      A -> b A | c      B -> b B | c
    static void createGrammarG1() {
        startSymbol = "S";
        addProduction("S", "d", "A");     // 1
        addProduction("S", "a", "B");     // 2
        addProduction("A", "b", "A");     // 3
        addProduction("A", "c");          // 4
        addProduction("B", "b", "B");     // 5
        addProduction("B", "c");          // 6
    }

    // ---------- LR(0) item:  A -> alpha . beta ----------
    static class Item {
        final int prod, dot;
        Item(int prod, int dot) { this.prod = prod; this.dot = dot; }
        public boolean equals(Object o) {
            return o instanceof Item && ((Item) o).prod == prod && ((Item) o).dot == dot;
        }
        public int hashCode() { return prod * 31 + dot; }
        public String toString() {
            Production p = productions.get(prod);
            StringBuilder sb = new StringBuilder(p.lhs + " ->");
            for (int i = 0; i <= p.rhs.size(); i++) {
                if (i == dot) sb.append(" .");
                if (i < p.rhs.size()) sb.append(" ").append(p.rhs.get(i));
            }
            if (p.rhs.isEmpty() && dot == 0) sb.append(" ").append(EPSILON);
            return sb.toString();
        }
    }

    // ---------- Canonical collection ----------
    static List<Set<Item>> states = new ArrayList<>();
    static Map<Integer, Map<String, Integer>> transitions = new LinkedHashMap<>();

    static boolean isComplete(Item it) { return it.dot == productions.get(it.prod).rhs.size(); }

    static String symbolAfterDot(Item it) {
        Production p = productions.get(it.prod);
        return it.dot < p.rhs.size() ? p.rhs.get(it.dot) : null;
    }

    // CLOSURE(I): add B -> . gamma for every item with the dot left of a non-terminal B, until nothing changes
    static Set<Item> closure(Set<Item> kernel) {
        Set<Item> result = new LinkedHashSet<>(kernel);
        boolean changed;
        do {
            changed = false;
            for (Item it : new ArrayList<>(result)) {
                Production p = productions.get(it.prod);
                if (it.dot < p.rhs.size() && nonTerminals.contains(p.rhs.get(it.dot)))
                    for (Production q : productions)
                        if (q.lhs.equals(p.rhs.get(it.dot)) && result.add(new Item(q.no, 0)))
                            changed = true;
            }
        } while (changed);
        return result;
    }

    // GOTO(I, X): move the dot over X in every item that has X after the dot, then take the CLOSURE
    static Set<Item> goTo(Set<Item> state, String symbol) {
        Set<Item> moved = new LinkedHashSet<>();
        for (Item it : state) {
            Production p = productions.get(it.prod);
            if (it.dot < p.rhs.size() && p.rhs.get(it.dot).equals(symbol))
                moved.add(new Item(it.prod, it.dot + 1));
        }
        return closure(moved);
    }

    static List<String> grammarSymbols() {
        List<String> symbols = new ArrayList<>(nonTerminals);
        symbols.addAll(terminals);
        symbols.remove(END);
        return symbols;
    }

    static void buildCanonicalCollection() {
        states.clear(); transitions.clear();
        Set<Item> start = new LinkedHashSet<>();
        start.add(new Item(0, 0));
        states.add(closure(start));
        List<String> symbols = grammarSymbols();
        for (int i = 0; i < states.size(); i++) {          // states grows while we loop
            transitions.put(i, new LinkedHashMap<>());
            for (String x : symbols) {
                Set<Item> next = goTo(states.get(i), x);
                if (next.isEmpty()) continue;
                int target = states.indexOf(next);          // same item set = same state
                if (target < 0) { states.add(next); target = states.size() - 1; }
                transitions.get(i).put(x, target);
            }
        }
    }

    static void printCollection() {
        System.out.println("\n========== CANONICAL COLLECTION OF LR(0) ITEMS ==========");
        for (int i = 0; i < states.size(); i++) {
            System.out.println("I" + i + ":");
            for (Item it : states.get(i)) System.out.println("    " + it);
            for (Map.Entry<String, Integer> e : transitions.get(i).entrySet())
                System.out.println("    GOTO(I" + i + ", " + e.getKey() + ") = I" + e.getValue());
        }
        System.out.println("Number of states: " + states.size());
    }

    // Hand-derived I0 = CLOSURE({S' -> . S}), used only to check the program
    static final String[] HAND_I0 = {"S' -> . S", "S -> . d A", "S -> . a B"};

    // Same algorithm as closure(), but prints why every item is added
    static Set<Item> closureWithTrace(Set<Item> kernel) {
        Set<Item> result = new LinkedHashSet<>(kernel);
        for (Item it : kernel) System.out.printf("   %-20s (start item)%n", it);
        boolean changed;
        do {
            changed = false;
            for (Item it : new ArrayList<>(result)) {
                String b = symbolAfterDot(it);
                if (b == null || !nonTerminals.contains(b)) continue;
                for (Production q : productions)
                    if (q.lhs.equals(b)) {
                        Item n = new Item(q.no, 0);
                        if (result.add(n)) {
                            changed = true;
                            System.out.printf("   %-20s (the dot is left of %s in %s: add every %s production)%n", n, b, it, b);
                        }
                    }
            }
        } while (changed);
        System.out.println("   No item has the dot left of a new non-terminal: stop.");
        return result;
    }

    static Set<String> itemStrings(Set<Item> set) {
        Set<String> s = new LinkedHashSet<>();
        for (Item it : set) s.add(it.toString());
        return s;
    }

    static void printSet(String title, Set<Item> set) {
        System.out.println(title);
        for (Item it : set) {
            boolean kernel = it.dot > 0 || it.prod == 0;
            System.out.printf("      %-20s %s%n", it, kernel ? "(moved item)" : "(added by CLOSURE)");
        }
    }

    public static void main(String[] args) {
        System.out.println("################ TASK A2 : CLOSURE AND GOTO ################");
        createGrammarG1();
        augmentAndIdentifySymbols();
        printGrammar();

        System.out.println("\n========== CLOSURE({S' -> . S}) step by step ==========");
        Set<Item> start = new LinkedHashSet<>();
        start.add(new Item(0, 0));
        Set<Item> traced = closureWithTrace(start);
        Set<Item> i0 = closure(start);
        System.out.println("\nclosure() returns I0 = " + itemStrings(i0));
        System.out.println("Traced version gives the same set: " + traced.equals(i0));
        System.out.println("Hand-derived I0          = " + Arrays.asList(HAND_I0));
        System.out.println(itemStrings(i0).equals(new LinkedHashSet<>(Arrays.asList(HAND_I0)))
                ? "VERIFIED: CLOSURE({S' -> . S}) is exactly the hand-derived state I0."
                : "DIFFERENT from the hand-derived I0!");

        System.out.println("\n========== GOTO(I0, X) for every grammar symbol X ==========");
        for (String x : grammarSymbols()) {
            if (x.equals(productions.get(0).lhs)) continue;      // S' never appears in a body
            Set<Item> g = goTo(i0, x);
            if (g.isEmpty()) System.out.println("GOTO(I0, " + x + ") = empty   (no item of I0 has " + x + " after the dot)");
            else printSet("GOTO(I0, " + x + ") =", g);
        }

        System.out.println("\n========== GOTO one level deeper ==========");
        Set<Item> afterD = goTo(i0, "d");
        Set<Item> afterDB = goTo(afterD, "b");
        printSet("GOTO(GOTO(I0, d), b) =", afterDB);
        Set<Item> afterDBB = goTo(afterDB, "b");
        printSet("GOTO(GOTO(GOTO(I0, d), b), b) =", afterDBB);
        System.out.println("Same item set as the one before it: " + afterDBB.equals(afterDB)
                + "  -> the canonical collection will reuse that state (a self-loop on b).");
        printSet("GOTO(GOTO(I0, d), c) =", goTo(afterD, "c"));
        System.out.println("   (only a complete item: a state where a reduction by A -> c happens)");
    }
}