import java.util.*;

public class taskB3 {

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

    // ---------- Parsing tables ----------
    // ACTION cells hold a SET of actions so that conflicts become visible
    static Map<Integer, Map<String, Set<String>>> action = new LinkedHashMap<>();
    static Map<Integer, Map<String, Integer>> gotoTable = new LinkedHashMap<>();
    static List<String> conflicts = new ArrayList<>();

    static class Conflict {
        final int state; final String symbol, type; final Set<String> entries;
        Conflict(int state, String symbol, String type, Set<String> entries) {
            this.state = state; this.symbol = symbol; this.type = type;
            this.entries = new LinkedHashSet<>(entries);
        }
    }
    static List<Conflict> conflictInfo = new ArrayList<>();

    static void addAction(int state, String terminal, String act) {
        action.get(state).computeIfAbsent(terminal, k -> new LinkedHashSet<>()).add(act);
    }

    // useFollow = false : LR(0)   (reduce in every column)
    // useFollow = true  : SLR(1)  (reduce only for terminals in FOLLOW(lhs))
    // returns true if the table has NO conflict
    static boolean buildTable(boolean useFollow) {
        action.clear(); gotoTable.clear();
        for (int i = 0; i < states.size(); i++) {
            action.put(i, new LinkedHashMap<>());
            gotoTable.put(i, new LinkedHashMap<>());
        }
        for (int i = 0; i < states.size(); i++) {
            // Rules 1 and 2: shifts and gotos come from the transitions
            for (Map.Entry<String, Integer> e : transitions.get(i).entrySet()) {
                if (nonTerminals.contains(e.getKey()))
                    gotoTable.get(i).put(e.getKey(), e.getValue());
                else
                    addAction(i, e.getKey(), "S" + e.getValue());
            }
            // Rules 3 and 4: reduces and accept come from the complete items
            for (Item it : states.get(i)) {
                Production p = productions.get(it.prod);
                if (it.dot < p.rhs.size()) continue;                 // not complete
                if (it.prod == 0) { addAction(i, END, "acc"); continue; }
                Set<String> cols = useFollow ? follow.get(p.lhs) : terminals;
                for (String t : cols) addAction(i, t, "r" + p.no);
            }
        }
        return detectConflicts();
    }

    // a cell with more than one action is a conflict
    static boolean detectConflicts() {
        conflicts.clear(); conflictInfo.clear();
        for (int i = 0; i < action.size(); i++)
            for (Map.Entry<String, Set<String>> e : action.get(i).entrySet())
                if (e.getValue().size() > 1) {
                    boolean shift = false; int reduces = 0;
                    for (String a : e.getValue()) {
                        if (a.startsWith("S")) shift = true;
                        if (a.startsWith("r")) reduces++;
                    }
                    String type = (shift && reduces > 0) ? "shift/reduce" : "reduce/reduce";
                    conflicts.add("State I" + i + ", symbol " + e.getKey() + ": " + type
                            + " conflict " + e.getValue());
                    conflictInfo.add(new Conflict(i, e.getKey(), type, e.getValue()));
                }
        return conflicts.isEmpty();
    }

    static String cell(int state, String terminal) {
        Set<String> a = action.get(state).get(terminal);
        return a == null ? "" : String.join("/", a);
    }

    static List<String> actionCols() {
        List<String> cols = new ArrayList<>(terminals);
        cols.remove(END); cols.add(END);
        return cols;
    }

    static int countBlanks() {
        int blanks = 0;
        for (int i = 0; i < action.size(); i++)
            for (String t : actionCols()) if (cell(i, t).isEmpty()) blanks++;
        return blanks;
    }

    static void printTable(String name) {
        System.out.println("\n========== " + name + " PARSING TABLE ==========");
        List<String> gotoCols = new ArrayList<>(nonTerminals);
        gotoCols.remove(productions.get(0).lhs);
        System.out.printf("%-6s", "I");
        for (String t : actionCols()) System.out.printf("%-8s", t);
        System.out.print("| ");
        for (String n : gotoCols) System.out.printf("%-6s", n);
        System.out.println();
        for (int i = 0; i < action.size(); i++) {
            System.out.printf("%-6d", i);
            for (String t : actionCols()) {
                String c = cell(i, t);
                System.out.printf("%-8s", c.isEmpty() ? "-" : c);
            }
            System.out.print("| ");
            for (String n : gotoCols) {
                Integer g = gotoTable.get(i).get(n);
                System.out.printf("%-6s", g == null ? "-" : g.toString());
            }
            System.out.println();
        }
        System.out.println("Blank ACTION cells (each one is an error entry): " + countBlanks());
        if (conflicts.isEmpty()) System.out.println("Grammar is " + name + ".");
        else {
            System.out.println("Grammar is NOT " + name + ":");
            for (String c : conflicts) System.out.println("  " + c);
        }
    }

    public static void main(String[] args) {
        System.out.println("################ TASK B3 : SLR(1) TABLE (G2) ################");
        createGrammarG2();
        augmentAndIdentifySymbols();
        printGrammar();
        computeFirst();
        computeFollow();
        printFirstFollow();
        buildCanonicalCollection();

        buildTable(false);                                    // LR(0) first, only to remember its conflicts
        List<Conflict> lr0Conflicts = new ArrayList<>(conflictInfo);
        System.out.println("\nLR(0) table for G2 has " + lr0Conflicts.size() + " conflict(s):");
        for (String c : conflicts) System.out.println("  " + c);

        boolean slr = buildTable(true);
        printTable("SLR(1)");
        System.out.println(slr ? "=> No cell holds two actions: G2 IS SLR(1)." : "=> G2 is NOT SLR(1).");

        System.out.println("\n========== HOW FOLLOW REMOVED EACH LR(0) CONFLICT ==========");
        for (Conflict c : lr0Conflicts) {
            System.out.println("State I" + c.state + ", symbol " + c.symbol + " (LR(0): " + c.entries + ")");
            for (String e : c.entries) {
                if (!e.startsWith("r")) continue;
                Production p = productions.get(Integer.parseInt(e.substring(1)));
                Set<String> fol = follow.get(p.lhs);
                if (!fol.contains(c.symbol))
                    System.out.println("   " + e + " (" + p + ") is now placed only under FOLLOW(" + p.lhs + ") = " + fol
                            + "; '" + c.symbol + "' is NOT in it, so " + e + " is removed from the '" + c.symbol + "' column.");
                else
                    System.out.println("   " + e + " stays: '" + c.symbol + "' IS in FOLLOW(" + p.lhs + ") = " + fol);
            }
            System.out.println("   SLR(1) cell ACTION[" + c.state + ", " + c.symbol + "] = " + cell(c.state, c.symbol)
                    + "  -> conflict " + (cell(c.state, c.symbol).contains("/") ? "REMAINS" : "removed"));
        }
    }
}