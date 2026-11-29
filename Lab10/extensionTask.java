import java.util.*;

public class extensionTask {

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

    // ================= Extension Part 1 : S -> L = R | R ; L -> * R | id ; R -> L =================
    static void createGrammarLR() {
        startSymbol = "S";
        addProduction("S", "L", "=", "R");    // 1
        addProduction("S", "R");              // 2
        addProduction("L", "*", "R");         // 3
        addProduction("L", "id");             // 4
        addProduction("R", "L");              // 5
    }

    // ================= Extension Part 2 : S -> A | B ; A -> a ; B -> a =================
    static void createGrammarRR() {
        startSymbol = "S";
        addProduction("S", "A");              // 1
        addProduction("S", "B");              // 2
        addProduction("A", "a");              // 3
        addProduction("B", "a");              // 4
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

    static void resetAll() {
        productions.clear(); nonTerminals.clear(); terminals.clear(); startSymbol = null;
        first.clear(); follow.clear(); states.clear(); transitions.clear();
        action.clear(); gotoTable.clear(); conflicts.clear(); conflictInfo.clear();
    }

    // reset, enter a grammar, augment it, compute FIRST/FOLLOW and the canonical collection
    static void loadGrammar(Runnable createGrammar) {
        resetAll();
        createGrammar.run();
        augmentAndIdentifySymbols();
        computeFirst();
        computeFollow();
        buildCanonicalCollection();
    }

    static void showConflictState(Conflict c) {
        System.out.println("State I" + c.state + " (symbol " + c.symbol + ", " + c.type + " " + c.entries + ") contains:");
        for (Item it : states.get(c.state)) System.out.println("      " + it);
    }

    // Both table builders are tried; a parser is only run when its table has no conflict
    static void tryBoth(String input) {
        boolean lr0 = buildTable(false);
        printTable("LR(0)");
        if (lr0) parse(input, "LR(0)");
        else System.out.println("Grammar is NOT LR(0). The LR(0) parser is NOT run.");

        boolean slr = buildTable(true);
        printTable("SLR(1)");
        if (slr) parse(input, "SLR(1)");
        else System.out.println("Grammar is NOT SLR(1). The SLR(1) parser is NOT run.");
    }

    static void part1() {
        System.out.println("\n################ EXTENSION PART 1 : A GRAMMAR THAT IS NOT EVEN SLR(1) ################");
        loadGrammar(extensionTask::createGrammarLR);
        printGrammar();
        printFirstFollow();
        printCollection();
        tryBoth("id = id");

        System.out.println("\n---------- Why the SLR(1) conflict happens ----------");
        buildTable(true);
        for (Conflict c : new ArrayList<>(conflictInfo)) {
            showConflictState(c);
            for (String e : c.entries) {
                if (!e.startsWith("r")) continue;
                Production p = productions.get(Integer.parseInt(e.substring(1)));
                System.out.println("   SLR(1) places " + e + " (" + p + ") under FOLLOW(" + p.lhs + ") = " + follow.get(p.lhs));
                System.out.println("   Why '" + c.symbol + "' is in FOLLOW(" + p.lhs + "):");
                System.out.println("        " + followReason(p.lhs, c.symbol, new HashSet<>()));
            }
            System.out.println("   The item " + "S -> L . = R" + " needs '=' to be shifted, and R -> L . is reduced under '=' too.");
        }
        System.out.println("\nThe grammar is NOT ambiguous: id = id has exactly one rightmost derivation");
        System.out.println("   S => L = R => L = L => L = id => id = id");
        System.out.println("FOLLOW(R) is too coarse: it mixes every context of R. In the state after L at the start of the");
        System.out.println("input, R -> L . can only be followed by $ (the R of S -> R), never by '='. A canonical LR(1) item");
        System.out.println("keeps that exact lookahead, so it has no conflict (see Challenge.java).");
    }

    static void part2() {
        System.out.println("\n################ EXTENSION PART 2 : A REDUCE/REDUCE CONFLICT ################");
        loadGrammar(extensionTask::createGrammarRR);
        printGrammar();
        printFirstFollow();
        printCollection();
        tryBoth("a");

        System.out.println("\n---------- Explanation ----------");
        buildTable(true);
        for (Conflict c : new ArrayList<>(conflictInfo)) showConflictState(c);
        System.out.println("After shifting 'a' the parser is in a state holding A -> a . and B -> a . . With $ next it must");
        System.out.println("decide whether this 'a' is an A or a B. FOLLOW(A) = FOLLOW(B) = {$}, so lookahead cannot help.");
        System.out.println("The string a has TWO parse trees, i.e. the grammar is ambiguous:");
        System.out.println();
        System.out.println("        S              S");
        System.out.println("        |              |");
        System.out.println("        A              B");
        System.out.println("        |              |");
        System.out.println("        a              a");
        System.out.println();
        System.out.println("Every LR parser (LR(0), SLR(1), LALR(1), canonical LR(1), any k) builds ONE rightmost derivation,");
        System.out.println("so no LR parser of any kind can accept an ambiguous grammar: the reduce/reduce conflict stays.");
    }

    public static void main(String[] args) {
        part1();
        part2();
    }
}