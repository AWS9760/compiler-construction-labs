import java.util.*;

public class taskA3 {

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

    // Hand-derived collection for G1 (used only for the comparison)
    static final String[][] HAND_COLLECTION = {
        {"S' -> . S", "S -> . d A", "S -> . a B"},     // I0
        {"S' -> S ."},                                 // I1
        {"S -> d . A", "A -> . b A", "A -> . c"},      // I2
        {"S -> a . B", "B -> . b B", "B -> . c"},      // I3
        {"S -> d A ."},                                // I4
        {"A -> b . A", "A -> . b A", "A -> . c"},      // I5
        {"A -> c ."},                                  // I6
        {"S -> a B ."},                                // I7
        {"B -> b . B", "B -> . b B", "B -> . c"},      // I8
        {"B -> c ."},                                  // I9
        {"A -> b A ."},                                // I10
        {"B -> b B ."},                                // I11
    };
    static final String[] HAND_TRANSITIONS = {
        "0 S 1", "0 d 2", "0 a 3", "2 A 4", "2 b 5", "2 c 6", "3 B 7", "3 b 8", "3 c 9",
        "5 A 10", "5 b 5", "5 c 6", "8 B 11", "8 b 8", "8 c 9"};

    static Set<String> itemStrings(Set<Item> set) {
        Set<String> s = new LinkedHashSet<>();
        for (Item it : set) s.add(it.toString());
        return s;
    }

    static void compareWithHand() {
        System.out.println("\n========== PROGRAM COLLECTION vs HAND-DERIVED COLLECTION ==========");
        int diff = 0;
        boolean[] matched = new boolean[states.size()];
        for (int h = 0; h < HAND_COLLECTION.length; h++) {
            Set<String> hs = new LinkedHashSet<>(Arrays.asList(HAND_COLLECTION[h]));
            int p = -1;
            for (int i = 0; i < states.size(); i++) if (itemStrings(states.get(i)).equals(hs)) p = i;
            if (p < 0) {
                diff++;
                System.out.println("Hand state I" + h + " " + hs + " is NOT produced by the program"
                        + " (reason: an item was added/missed by hand in CLOSURE or GOTO)");
            } else {
                matched[p] = true;
                if (p != h) {
                    diff++;
                    System.out.println("Hand I" + h + " = program I" + p + ": same items, different number"
                            + " (reason: the program numbers states in the order it visits the symbols "
                            + grammarSymbols() + ")");
                }
            }
        }
        for (int i = 0; i < states.size(); i++)
            if (!matched[i]) {
                diff++;
                System.out.println("Program state I" + i + " " + itemStrings(states.get(i)) + " is missing from the hand collection");
            }
        Set<String> prog = new LinkedHashSet<>();
        for (int i = 0; i < states.size(); i++)
            for (Map.Entry<String, Integer> e : transitions.get(i).entrySet())
                prog.add(i + " " + e.getKey() + " " + e.getValue());
        Set<String> hand = new LinkedHashSet<>(Arrays.asList(HAND_TRANSITIONS));
        for (String t : hand) if (!prog.contains(t)) { diff++; System.out.println("Hand transition " + t + " not in program"); }
        for (String t : prog) if (!hand.contains(t)) { diff++; System.out.println("Program transition " + t + " not in hand collection"); }
        if (diff == 0)
            System.out.println("No differences: all " + states.size() + " states (same numbering) and all "
                    + prog.size() + " transitions match the hand-derived collection.");
        else System.out.println(diff + " difference(s) found.");
    }

    static void listCompleteStates() {
        System.out.println("\n========== STATES THAT CONSIST ONLY OF COMPLETE ITEMS ==========");
        for (int i = 0; i < states.size(); i++) {
            boolean all = true;
            for (Item it : states.get(i)) if (!isComplete(it)) all = false;
            if (!all) continue;
            for (Item it : states.get(i))
                System.out.printf("I%-3d %-14s -> %s%n", i, it, it.prod == 0 ? "ACCEPT (under $)"
                        : "reduce by production " + it.prod + " (" + productions.get(it.prod) + ")");
        }
        int mixed = 0;
        for (int i = 0; i < states.size(); i++) {
            boolean hasComplete = false, hasOther = false;
            for (Item it : states.get(i)) { if (isComplete(it)) hasComplete = true; else hasOther = true; }
            if (hasComplete && hasOther) { mixed++; System.out.println("I" + i + " mixes a complete item with other items"); }
        }
        if (mixed == 0) System.out.println("No state mixes a complete item with other items (a first sign that G1 is LR(0)).");
    }

    static void printTransitionTable() {
        System.out.println("\n========== TRANSITION (GOTO) TABLE ==========");
        List<String> syms = grammarSymbols();
        syms.remove(productions.get(0).lhs);
        System.out.printf("%-6s", "I");
        for (String s : syms) System.out.printf("%-6s", s);
        System.out.println();
        for (int i = 0; i < states.size(); i++) {
            System.out.printf("%-6d", i);
            for (String s : syms) {
                Integer t = transitions.get(i).get(s);
                System.out.printf("%-6s", t == null ? "-" : "I" + t);
            }
            System.out.println();
        }
    }

    public static void main(String[] args) {
        System.out.println("################ TASK A3 : CANONICAL COLLECTION (G1) ################");
        createGrammarG1();
        augmentAndIdentifySymbols();
        printGrammar();
        buildCanonicalCollection();
        printCollection();
        printTransitionTable();
        compareWithHand();
        listCompleteStates();
    }
}