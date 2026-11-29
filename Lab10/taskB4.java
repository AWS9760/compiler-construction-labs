import java.util.*;

public class taskB4 {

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

    // ================= Shared: the LR parsing algorithm =================
    static boolean verbose = true;
    static int lastStep, lastState;
    static String lastSymbol = "", lastMessage = "";
    static List<String[]> trace = new ArrayList<>();        // {step, stack, input, action}

    static void row(int step, List<String> stack, List<String> input, String act) {
        trace.add(new String[]{"" + step, String.join(" ", stack), String.join(" ", input), act});
        if (verbose)
            System.out.printf("%-5d%-40s%-26s%s%n", step, String.join(" ", stack),
                              String.join(" ", input), act);
    }

    static boolean stop(int step, int state, String a, boolean ok, String msg) {
        lastStep = step; lastState = state; lastSymbol = a; lastMessage = msg;
        return ok;
    }

    static boolean parse(String text, String name) {
        List<String> tokens = new ArrayList<>();
        if (!text.trim().isEmpty()) tokens.addAll(Arrays.asList(text.trim().split("\\s+")));
        tokens.add(END);

        List<String> stack = new ArrayList<>();     // alternating: state, symbol, state, ...
        stack.add("0");
        int ip = 0, step = 0;
        trace.clear();
        if (verbose) {
            System.out.println("\n========== PARSING TRACE (" + name + ") : " + text + " ==========");
            System.out.printf("%-5s%-40s%-26s%s%n", "Step", "Stack", "Input", "Action");
        }
        while (true) {
            step++;
            int state = Integer.parseInt(stack.get(stack.size() - 1));
            String a = tokens.get(ip);
            List<String> rest = new ArrayList<>(tokens.subList(ip, tokens.size()));
            List<String> before = new ArrayList<>(stack);

            if (!terminals.contains(a)) {
                String m = "ERROR: unknown symbol " + a;
                row(step, before, rest, m);
                return stop(step, state, a, false, m);
            }
            String act = cell(state, a);

            if (act.isEmpty()) {                                    // blank cell = syntax error
                List<String> expected = new ArrayList<>();
                for (String t : actionCols()) if (!cell(state, t).isEmpty()) expected.add(t);
                String m = "ERROR: no entry for ACTION[" + state + ", " + a + "]; expected one of " + expected;
                row(step, before, rest, m);
                return stop(step, state, a, false, m);
            }
            if (act.equals("acc")) { row(step, before, rest, "ACCEPT"); return stop(step, state, a, true, "ACCEPT"); }

            if (act.startsWith("S")) {                              // SHIFT
                int target = Integer.parseInt(act.substring(1));
                stack.add(a);
                stack.add(String.valueOf(target));
                ip++;
                row(step, before, rest, "Shift " + a + ", go to state " + target);
            } else {                                                // REDUCE (ip does not move)
                Production p = productions.get(Integer.parseInt(act.substring(1)));
                for (int k = 0; k < 2 * p.rhs.size(); k++) stack.remove(stack.size() - 1);
                int top = Integer.parseInt(stack.get(stack.size() - 1));
                Integer g = gotoTable.get(top).get(p.lhs);
                if (g == null) {
                    String m = "ERROR: no GOTO[" + top + ", " + p.lhs + "]";
                    row(step, before, rest, m);
                    return stop(step, state, a, false, m);
                }
                stack.add(p.lhs);
                stack.add(g.toString());
                row(step, before, rest, "Reduce by " + p.no + ": " + p
                        + ", GOTO[" + top + ", " + p.lhs + "] = " + g);
            }
        }
    }

    static void printResult(String text, boolean ok) {
        System.out.println("Result for \"" + text + "\" : " + (ok ? "ACCEPT"
                : "REJECT / SYNTAX ERROR at step " + lastStep));
    }

    // Reads more input strings from the keyboard (blank line ends)
    static void interactive(boolean lr0, boolean slr) {
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print("\nEnter input string (tokens separated by spaces, blank line to quit): ");
            if (!sc.hasNextLine()) break;
            String s = sc.nextLine().trim();
            if (s.isEmpty()) break;
            if (lr0) { buildTable(false); boolean r = parse(s, "LR(0)");
                       System.out.println("LR(0)  parser : " + (r ? "ACCEPT" : "REJECT (step " + lastStep + ")")); }
            if (slr) { buildTable(true); boolean r = parse(s, "SLR(1)");
                       System.out.println("SLR(1) parser : " + (r ? "ACCEPT" : "REJECT (step " + lastStep + ")")); }
        }
    }

    static final String[][] G2_TESTS = {
        {"Valid Input 1",   "num - num / num",     "ACCEPT"},
        {"Valid Input 2",   "( num - num ) / num", "ACCEPT"},
        {"Valid Input 3",   "num",                 "ACCEPT"},
        {"Valid Input 4",   "num / num / num",     "ACCEPT"},
        {"Valid Input 5",   "num - num - num",     "ACCEPT"},
        {"Valid Input 6",   "( ( num ) )",         "ACCEPT"},
        {"Invalid Input 1", "num - / num",         "REJECT"},
        {"Invalid Input 2", "( num - num",         "REJECT"},
        {"Invalid Input 3", "num / - num",         "REJECT"},
        {"Invalid Input 4", "num num",             "REJECT"},
        {"Invalid Input 5", "( )",                 "REJECT"},
        {"Invalid Input 6", ") num (",             "REJECT"},
    };

    /*
     * HAND TRACE of  num - num - num  (done on paper before running):
     * Step  Stack                  Input              Action
     * 1     0                      num - num - num $  Shift num, go to state 5
     * 2     0 num 5                - num - num $      Reduce by 6: F -> num, GOTO[0, F] = 3
     * 3     0 F 3                  - num - num $      Reduce by 4: T -> F, GOTO[0, T] = 2
     * 4     0 T 2                  - num - num $      Reduce by 2: S -> T, GOTO[0, S] = 1
     * 5     0 S 1                  - num - num $      Shift -, go to state 6
     * 6     0 S 1 - 6              num - num $        Shift num, go to state 5
     * 7     0 S 1 - 6 num 5        - num $            Reduce by 6: F -> num, GOTO[6, F] = 3
     * 8     0 S 1 - 6 F 3          - num $            Reduce by 4: T -> F, GOTO[6, T] = 9
     * 9     0 S 1 - 6 T 9          - num $            Reduce by 1: S -> S - T, GOTO[0, S] = 1
     * 10    0 S 1                  - num $            Shift -, go to state 6
     * 11    0 S 1 - 6              num $              Shift num, go to state 5
     * 12    0 S 1 - 6 num 5        $                  Reduce by 6: F -> num, GOTO[6, F] = 3
     * 13    0 S 1 - 6 F 3          $                  Reduce by 4: T -> F, GOTO[6, T] = 9
     * 14    0 S 1 - 6 T 9          $                  Reduce by 1: S -> S - T, GOTO[0, S] = 1
     * 15    0 S 1                  $                  ACCEPT
     * Decision: the FIRST (leftmost) - is reduced first, at step 9, where S -> S - T is reduced
     * while "- num $" is still in the input: (num - num) - num, because - is left associative.
     */
    static final String[][] HAND_TRACE = {
        {"0", "num - num - num $", "Shift num, go to state 5"},
        {"0 num 5", "- num - num $", "Reduce by 6: F -> num, GOTO[0, F] = 3"},
        {"0 F 3", "- num - num $", "Reduce by 4: T -> F, GOTO[0, T] = 2"},
        {"0 T 2", "- num - num $", "Reduce by 2: S -> T, GOTO[0, S] = 1"},
        {"0 S 1", "- num - num $", "Shift -, go to state 6"},
        {"0 S 1 - 6", "num - num $", "Shift num, go to state 5"},
        {"0 S 1 - 6 num 5", "- num $", "Reduce by 6: F -> num, GOTO[6, F] = 3"},
        {"0 S 1 - 6 F 3", "- num $", "Reduce by 4: T -> F, GOTO[6, T] = 9"},
        {"0 S 1 - 6 T 9", "- num $", "Reduce by 1: S -> S - T, GOTO[0, S] = 1"},
        {"0 S 1", "- num $", "Shift -, go to state 6"},
        {"0 S 1 - 6", "num $", "Shift num, go to state 5"},
        {"0 S 1 - 6 num 5", "$", "Reduce by 6: F -> num, GOTO[6, F] = 3"},
        {"0 S 1 - 6 F 3", "$", "Reduce by 4: T -> F, GOTO[6, T] = 9"},
        {"0 S 1 - 6 T 9", "$", "Reduce by 1: S -> S - T, GOTO[0, S] = 1"},
        {"0 S 1", "$", "ACCEPT"},
    };

    static List<String> reductionInputs = new ArrayList<>();

    // Which operator was reduced first? Looks at the first reduction by "X -> X op Y" in the trace
    static void reportOrder(String text, String op) {
        int total = 0;
        for (String s : text.split("\\s+")) if (s.equals(op)) total++;
        for (String[] r : trace) {
            if (!r[3].startsWith("Reduce") || !r[3].contains(" " + op + " ")) continue;
            int left = 0;
            for (String s : r[2].split("\\s+")) if (s.equals(op)) left++;
            System.out.println("=> In \"" + text + "\" the first reduction by " + r[3].substring(r[3].indexOf(':') + 2, r[3].indexOf(',')) + " happens at step "
                    + r[0] + " while the input is still \"" + r[2] + "\": the "
                    + (left == total - 1 ? "FIRST (leftmost)" : "LAST (rightmost)") + " " + op + " is reduced first.");
            return;
        }
    }

    static void compareWithHandTrace() {
        System.out.println("\n========== PROGRAM TRACE vs HAND TRACE (num - num - num) ==========");
        int diff = 0;
        for (int i = 0; i < Math.max(trace.size(), HAND_TRACE.length); i++) {
            if (i >= trace.size() || i >= HAND_TRACE.length) { diff++; continue; }
            String[] p = trace.get(i), h = HAND_TRACE[i];
            if (!(p[1].equals(h[0]) && p[2].equals(h[1]) && p[3].equals(h[2]))) {
                diff++; System.out.println("Step " + p[0] + " differs");
            }
        }
        System.out.println(diff == 0 ? "All " + HAND_TRACE.length + " steps match the hand trace." : diff + " step(s) differ.");
    }

    public static void main(String[] args) {
        System.out.println("################ TASK B4 : PARSE WITH THE SLR(1) TABLE (G2) ################");
        createGrammarG2();
        augmentAndIdentifySymbols();
        printGrammar();
        computeFirst();
        computeFollow();
        buildCanonicalCollection();
        if (!buildTable(true)) { printTable("SLR(1)"); System.out.println("Not SLR(1): parser not run."); return; }
        printTable("SLR(1)");

        boolean r = parse("num - num / num", "SLR(1)");
        printResult("num - num / num", r);

        System.out.println("\n################ ALL G2 TEST CASES (Section 21) ################");
        List<String> summary = new ArrayList<>();
        for (String[] t : G2_TESTS) {
            boolean ok = parse(t[1], "SLR(1)");
            printResult(t[1], ok);
            if (t[1].equals("num - num - num")) { reportOrder(t[1], "-"); compareWithHandTrace(); }
            if (t[1].equals("num / num / num")) reportOrder(t[1], "/");
            String got = ok ? "ACCEPT" : "REJECT";
            summary.add(String.format("%-16s %-22s %-9s %-8s %-6s %s", t[0], t[1], t[2], got,
                    ok ? "" + lastStep : "" + lastStep, got.equals(t[2]) ? "YES" : "NO"));
        }
        System.out.println("\n========== SUMMARY (SLR(1) parser, G2) ==========");
        System.out.printf("%-16s %-22s %-9s %-8s %-6s %s%n", "Test", "Input", "Expected", "SLR(1)", "Steps", "As expected?");
        for (String s : summary) System.out.println(s);
        System.out.println("(The LR(0) parser is not applicable to G2: its LR(0) table has conflicts.)");

        interactive(false, true);
    }
}