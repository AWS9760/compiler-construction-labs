import java.util.*;

public class taskB5 {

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

    // result of one parse, kept so that two parsers can be compared
    static class Result {
        boolean ok; int step, state; String symbol, msg; List<String[]> trace;
    }

    static Result run(String text, boolean slr) {
        buildTable(slr);
        Result r = new Result();
        r.ok = parse(text, slr ? "SLR(1)" : "LR(0)");
        r.step = lastStep; r.state = lastState; r.symbol = lastSymbol; r.msg = lastMessage;
        r.trace = new ArrayList<>(trace);
        return r;
    }

    static final String[][] G1_TESTS = {
        {"Valid Input 1",   "d c",       "ACCEPT"},
        {"Valid Input 2",   "d b c",     "ACCEPT"},
        {"Valid Input 3",   "d b b c",   "ACCEPT"},
        {"Valid Input 4",   "a c",       "ACCEPT"},
        {"Valid Input 5",   "a b b c",   "ACCEPT"},
        {"Invalid Input 1", "d",         "REJECT"},
        {"Invalid Input 2", "d b",       "REJECT"},
        {"Invalid Input 3", "a d c",     "REJECT"},
        {"Invalid Input 4", "c",         "REJECT"},
        {"Invalid Input 5", "d c c",     "REJECT"},
        {"Invalid Input 6", "d b b c c", "REJECT"},
        {"Invalid Input 7", "b c",       "REJECT"},
        {"Invalid Input 8", "a b b",     "REJECT"},
    };

    public static void main(String[] args) {
        System.out.println("################ TASK B5 : LR(0) vs SLR(1) ON GRAMMAR G1 ################");
        createGrammarG1();
        augmentAndIdentifySymbols();
        printGrammar();
        computeFirst();
        computeFollow();
        printFirstFollow();
        buildCanonicalCollection();

        buildTable(false); printTable("LR(0)");  int blanksLR0 = countBlanks();
        buildTable(true);  printTable("SLR(1)"); int blanksSLR = countBlanks();

        verbose = false;
        List<Result[]> results = new ArrayList<>();
        for (String[] t : G1_TESTS) results.add(new Result[]{run(t[1], false), run(t[1], true)});
        verbose = true;

        System.out.println("\n========== COMPARISON TABLE (G1, every input of Section 21) ==========");
        System.out.printf("%-16s %-12s %-9s %-8s %-6s %-8s %-6s %s%n", "Test", "Input", "Expected",
                "LR(0)", "Step", "SLR(1)", "Step", "Same step?");
        for (int i = 0; i < G1_TESTS.length; i++) {
            Result a = results.get(i)[0], b = results.get(i)[1];
            System.out.printf("%-16s %-12s %-9s %-8s %-6d %-8s %-6d %s%n", G1_TESTS[i][0], G1_TESTS[i][1], G1_TESTS[i][2],
                    a.ok ? "ACCEPT" : "REJECT", a.step, b.ok ? "ACCEPT" : "REJECT", b.step, a.step == b.step ? "yes" : "NO");
        }
        boolean allOk = true;
        for (int i = 0; i < G1_TESTS.length; i++) {
            String exp = G1_TESTS[i][2];
            if (!(results.get(i)[0].ok ? "ACCEPT" : "REJECT").equals(exp)) allOk = false;
            if (!(results.get(i)[1].ok ? "ACCEPT" : "REJECT").equals(exp)) allOk = false;
        }
        System.out.println(allOk ? "Both parsers give the expected result on every input." : "Some result is NOT as expected!");

        System.out.println("\n========== BLANK ACTION CELLS ==========");
        System.out.println("LR(0)  table: " + blanksLR0 + " blank cells");
        System.out.println("SLR(1) table: " + blanksSLR + " blank cells  (" + (blanksSLR - blanksLR0) + " more)");
        System.out.println("FOLLOW(S) = FOLLOW(A) = FOLLOW(B) = {$}, so every reduce row r1..r6 keeps only its $ entry in SLR(1);");
        System.out.println("each of the 6 reduce rows loses 4 entries: 6 x 4 = 24 extra blanks.");

        System.out.println("\n========== INPUTS WHERE THE TWO PARSERS STOP AT DIFFERENT STEPS ==========");
        for (int i = 0; i < G1_TESTS.length; i++) {
            Result a = results.get(i)[0], b = results.get(i)[1];
            if (a.step == b.step) continue;
            String text = G1_TESTS[i][1];
            buildTable(false);
            String lr0cell = cell(b.state, b.symbol);
            System.out.println("Input \"" + text + "\":");
            System.out.println("   At step " + b.step + " both parsers are in state I" + b.state + " with next symbol '" + b.symbol + "'.");
            if (lr0cell.startsWith("r")) {
                Production p = productions.get(Integer.parseInt(lr0cell.substring(1)));
                System.out.println("   SLR(1): ACTION[" + b.state + ", " + b.symbol + "] is blank because '" + b.symbol
                        + "' is not in FOLLOW(" + p.lhs + ") = " + follow.get(p.lhs) + "  -> error at step " + b.step + ".");
                System.out.println("   LR(0) : ACTION[" + b.state + ", " + b.symbol + "] = " + lr0cell
                        + " (zero lookahead: reduce in every column), so it continues:");
            }
            int extra = 0;
            for (String[] r : a.trace) {
                if (Integer.parseInt(r[0]) < b.step) continue;
                System.out.printf("        step %-3s %-24s %-10s %s%n", r[0], r[1], r[2], r[3]);
                if (r[3].startsWith("Reduce")) extra++;
            }
            System.out.println("   LR(0) finds the error at step " + a.step + ": " + (a.step - b.step)
                    + " step(s) later, after " + extra + " extra reduction(s).");
            System.out.println("   Full LR(0) trace :");
            run(text, false);
            System.out.println("   Full SLR(1) trace:");
            verbose = true; run(text, true);
        }
    }
}