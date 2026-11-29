import java.util.*;

public class LRParserLab {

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

    static List<Production> productions = new ArrayList<>();      // index = production number
    static Set<String> nonTerminals = new LinkedHashSet<>();
    static Set<String> terminals = new LinkedHashSet<>();         // includes $
    static String startSymbol;
    static Map<String, Set<String>> first = new LinkedHashMap<>();
    static Map<String, Set<String>> follow = new LinkedHashMap<>();

    // ---------- Canonical collection ----------
    static List<Set<Item>> states = new ArrayList<>();
    static Map<Integer, Map<String, Integer>> transitions = new LinkedHashMap<>();

    // ---------- Parsing tables ----------
    // ACTION cells hold a SET of actions so that conflicts become visible
    static Map<Integer, Map<String, Set<String>>> action = new LinkedHashMap<>();
    static Map<Integer, Map<String, Integer>> gotoTable = new LinkedHashMap<>();
    static List<String> conflicts = new ArrayList<>();

    public static void main(String[] args) {
        createGrammar();
        augmentAndIdentifySymbols();
        printGrammar();
        computeFirst();
        computeFollow();
        printFirstFollow();

        buildCanonicalCollection();
        printCollection();

        Scanner sc = new Scanner(System.in);
        System.out.print("\nEnter input string (tokens separated by spaces): ");
        String input = sc.nextLine();

        System.out.println("\n################ ACTIVITY A : LR(0) ################");
        boolean lr0 = buildTable(false);
        printTable("LR(0)");
        boolean resultA = false;
        if (lr0) resultA = parse(input, "LR(0)");
        else System.out.println("Grammar is NOT LR(0). The LR(0) parser is not run.");

        System.out.println("\n################ ACTIVITY B : SLR(1) ################");
        boolean slr = buildTable(true);
        printTable("SLR(1)");
        boolean resultB = false;
        if (slr) resultB = parse(input, "SLR(1)");
        else System.out.println("Grammar is NOT SLR(1). The SLR(1) parser is not run.");

        System.out.println("\nLR(0)   parser : " + verdict(lr0, resultA));
        System.out.println("SLR(1)  parser : " + verdict(slr, resultB));
    }

    static String verdict(boolean tableOk, boolean accepted) {
        if (!tableOk) return "not applicable (conflicts)";
        return accepted ? "ACCEPT" : "REJECT";
    }

    // ================= Grammar =================
    static void createGrammar() {
        startSymbol = "S";
        addProduction("S", "A", "A");
        addProduction("A", "a", "A");
        addProduction("A", "b");
    }

    // addProduction("A", "a", "A") stores  A -> a A ;  addProduction("A") stores  A -> epsilon
    static void addProduction(String lhs, String... body) {
        nonTerminals.add(lhs);
        productions.add(new Production(productions.size() + 1, lhs, Arrays.asList(body)));
    }

    // Production 0 is S' -> S (the augmented production).  Rebuild numbering.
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

    // ================= FIRST and FOLLOW (needed for SLR(1)) =================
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
            System.out.println("FIRST(" + nt + ") = " + first.get(nt)
                    + "      FOLLOW(" + nt + ") = " + follow.get(nt));
    }

    // ============ ACTIVITY A, Steps 2-3: CLOSURE, GOTO, canonical collection ============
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

    static Set<Item> goTo(Set<Item> state, String symbol) {
        Set<Item> moved = new LinkedHashSet<>();
        for (Item it : state) {
            Production p = productions.get(it.prod);
            if (it.dot < p.rhs.size() && p.rhs.get(it.dot).equals(symbol))
                moved.add(new Item(it.prod, it.dot + 1));
        }
        return closure(moved);
    }

    static void buildCanonicalCollection() {
        Set<Item> start = new LinkedHashSet<>();
        start.add(new Item(0, 0));
        states.add(closure(start));
        List<String> symbols = new ArrayList<>(nonTerminals);
        symbols.addAll(terminals);
        symbols.remove(END);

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
                System.out.println("    GOTO(I" + i + ", " + e.getKey()
                        + ") = I" + e.getValue());
        }
        System.out.println("Number of states: " + states.size());
    }

    // ======= ACTIVITY A, Step 4 and ACTIVITY B, Step 2: build the table =======
    static void addAction(int state, String terminal, String act) {
        action.get(state).computeIfAbsent(terminal, k -> new LinkedHashSet<>()).add(act);
    }

    // useFollow = false : LR(0)   (reduce in every column)
    // useFollow = true  : SLR(1)  (reduce only for terminals in FOLLOW(lhs))
    // returns true if the table has NO conflict
    static boolean buildTable(boolean useFollow) {
        action.clear(); gotoTable.clear(); conflicts.clear();
        for (int i = 0; i < states.size(); i++) {
            action.put(i, new LinkedHashMap<>());
            gotoTable.put(i, new LinkedHashMap<>());
        }
        for (int i = 0; i < states.size(); i++) {
            // shifts and gotos come from the transitions
            for (Map.Entry<String, Integer> e : transitions.get(i).entrySet()) {
                if (nonTerminals.contains(e.getKey()))
                    gotoTable.get(i).put(e.getKey(), e.getValue());
                else
                    addAction(i, e.getKey(), "S" + e.getValue());
            }
            // reduces and accept come from the complete items
            for (Item it : states.get(i)) {
                Production p = productions.get(it.prod);
                if (it.dot < p.rhs.size()) continue;                 // not complete
                if (it.prod == 0) { addAction(i, END, "acc"); continue; }
                Set<String> cols = useFollow ? follow.get(p.lhs) : terminals;
                for (String t : cols) addAction(i, t, "r" + p.no);
            }
        }
        // conflict detection
        for (int i = 0; i < states.size(); i++)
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
                }
        return conflicts.isEmpty();
    }

    static String cell(int state, String terminal) {
        Set<String> a = action.get(state).get(terminal);
        return a == null ? "" : String.join("/", a);
    }

    static void printTable(String name) {
        System.out.println("\n========== " + name + " PARSING TABLE ==========");
        List<String> actionCols = new ArrayList<>(terminals);
        actionCols.remove(END); actionCols.add(END);
        List<String> gotoCols = new ArrayList<>(nonTerminals);
        gotoCols.remove(productions.get(0).lhs);

        System.out.printf("%-6s", "I");
        for (String t : actionCols) System.out.printf("%-8s", t);
        System.out.print("| ");
        for (String n : gotoCols) System.out.printf("%-6s", n);
        System.out.println();
        int blanks = 0;
        for (int i = 0; i < states.size(); i++) {
            System.out.printf("%-6d", i);
            for (String t : actionCols) {
                String c = cell(i, t);
                if (c.isEmpty()) blanks++;
                System.out.printf("%-8s", c.isEmpty() ? "-" : c);
            }
            System.out.print("| ");
            for (String n : gotoCols) {
                Integer g = gotoTable.get(i).get(n);
                System.out.printf("%-6s", g == null ? "-" : g.toString());
            }
            System.out.println();
        }
        System.out.println("Blank ACTION cells (each one is an error entry): " + blanks);
        if (conflicts.isEmpty()) System.out.println("Grammar is " + name + ".");
        else {
            System.out.println("Grammar is NOT " + name + ":");
            for (String c : conflicts) System.out.println("  " + c);
        }
    }

    // ================= Shared: the LR parsing algorithm =================
    static void row(int step, List<String> stack, List<String> input, String act) {
        System.out.printf("%-5d%-34s%-24s%s%n", step, String.join(" ", stack),
                          String.join(" ", input), act);
    }

    static boolean parse(String text, String name) {
        List<String> tokens = new ArrayList<>();
        if (!text.trim().isEmpty()) tokens.addAll(Arrays.asList(text.trim().split("\\s+")));
        tokens.add(END);

        List<String> stack = new ArrayList<>();     // alternating: state, symbol, state, ...
        stack.add("0");
        int ip = 0, step = 0;

        System.out.println("\n========== PARSING TRACE (" + name + ") ==========");
        System.out.printf("%-5s%-34s%-24s%s%n", "Step", "Stack", "Input", "Action");

        while (true) {
            step++;
            int state = Integer.parseInt(stack.get(stack.size() - 1));
            String a = tokens.get(ip);
            List<String> rest = new ArrayList<>(tokens.subList(ip, tokens.size()));
            List<String> before = new ArrayList<>(stack);

            if (!terminals.contains(a)) {
                row(step, before, rest, "ERROR: unknown symbol " + a);
                return false;
            }
            String act = cell(state, a);

            if (act.isEmpty()) {                                    // blank cell = syntax error
                List<String> expected = new ArrayList<>();
                for (String t : terminals) if (!cell(state, t).isEmpty()) expected.add(t);
                row(step, before, rest, "ERROR: no entry for ACTION[" + state + ", " + a
                        + "]; expected one of " + expected);
                return false;
            }
            if (act.equals("acc")) { row(step, before, rest, "ACCEPT"); return true; }

            if (act.startsWith("S")) {                              // SHIFT
                int target = Integer.parseInt(act.substring(1));
                stack.add(a);
                stack.add(String.valueOf(target));
                ip++;
                row(step, before, rest, "Shift " + a + ", go to state " + target);
            } else {                                                // REDUCE
                Production p = productions.get(Integer.parseInt(act.substring(1)));
                for (int k = 0; k < 2 * p.rhs.size(); k++) stack.remove(stack.size() - 1);
                int top = Integer.parseInt(stack.get(stack.size() - 1));
                Integer g = gotoTable.get(top).get(p.lhs);
                if (g == null) {
                    row(step, before, rest, "ERROR: no GOTO[" + top + ", " + p.lhs + "]");
                    return false;
                }
                stack.add(p.lhs);
                stack.add(g.toString());
                row(step, before, rest, "Reduce by " + p.no + ": " + p
                        + ", GOTO[" + top + ", " + p.lhs + "] = " + g);
            }
        }
    }
}

