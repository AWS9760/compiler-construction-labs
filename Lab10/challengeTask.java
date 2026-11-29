import java.util.*;

public class challengeTask {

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

    // =====================================================================
    // CHALLENGE : canonical LR(1)  -  item [A -> alpha . beta, a]
    // =====================================================================
    static class LR1Item {
        final int prod, dot; final String la;
        LR1Item(int prod, int dot, String la) { this.prod = prod; this.dot = dot; this.la = la; }
        public boolean equals(Object o) {
            if (!(o instanceof LR1Item)) return false;
            LR1Item x = (LR1Item) o;
            return x.prod == prod && x.dot == dot && x.la.equals(la);
        }
        public int hashCode() { return (prod * 31 + dot) * 31 + la.hashCode(); }
        Item core() { return new Item(prod, dot); }
        public String toString() { return "[" + core() + ", " + la + "]"; }
    }

    static List<Set<LR1Item>> states1 = new ArrayList<>();
    static Map<Integer, Map<String, Integer>> transitions1 = new LinkedHashMap<>();

    // CLOSURE: for [A -> alpha . B beta, a] add [B -> . gamma, b] for every b in FIRST(beta a)
    static Set<LR1Item> closure1(Set<LR1Item> kernel) {
        Set<LR1Item> result = new LinkedHashSet<>(kernel);
        boolean changed;
        do {
            changed = false;
            for (LR1Item it : new ArrayList<>(result)) {
                Production p = productions.get(it.prod);
                if (it.dot >= p.rhs.size() || !nonTerminals.contains(p.rhs.get(it.dot))) continue;
                String B = p.rhs.get(it.dot);
                List<String> betaA = new ArrayList<>(p.rhs.subList(it.dot + 1, p.rhs.size()));
                betaA.add(it.la);
                Set<String> las = firstOfSequence(betaA);
                for (Production q : productions)
                    if (q.lhs.equals(B))
                        for (String b : las)
                            if (!b.equals(EPSILON) && result.add(new LR1Item(q.no, 0, b))) changed = true;
            }
        } while (changed);
        return result;
    }

    // GOTO moves the dot exactly as before and keeps the lookahead
    static Set<LR1Item> goTo1(Set<LR1Item> state, String symbol) {
        Set<LR1Item> moved = new LinkedHashSet<>();
        for (LR1Item it : state) {
            Production p = productions.get(it.prod);
            if (it.dot < p.rhs.size() && p.rhs.get(it.dot).equals(symbol))
                moved.add(new LR1Item(it.prod, it.dot + 1, it.la));
        }
        return closure1(moved);
    }

    static void buildCollection1() {
        states1.clear(); transitions1.clear();
        Set<LR1Item> start = new LinkedHashSet<>();
        start.add(new LR1Item(0, 0, END));                    // [S' -> . S, $]
        states1.add(closure1(start));
        List<String> symbols = grammarSymbols();
        for (int i = 0; i < states1.size(); i++) {
            transitions1.put(i, new LinkedHashMap<>());
            for (String x : symbols) {
                Set<LR1Item> next = goTo1(states1.get(i), x);
                if (next.isEmpty()) continue;
                int target = states1.indexOf(next);
                if (target < 0) { states1.add(next); target = states1.size() - 1; }
                transitions1.get(i).put(x, target);
            }
        }
    }

    static Set<Item> core(Set<LR1Item> s) {
        Set<Item> c = new LinkedHashSet<>();
        for (LR1Item it : s) c.add(it.core());
        return c;
    }

    // one line per core, lookaheads joined with /
    static List<String> describe(Set<LR1Item> s) {
        Map<String, List<String>> g = new LinkedHashMap<>();
        for (LR1Item it : s) g.computeIfAbsent(it.core().toString(), k -> new ArrayList<>()).add(it.la);
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : g.entrySet())
            out.add("[" + e.getKey() + ", " + String.join("/", e.getValue()) + "]");
        return out;
    }

    static void printCollection1() {
        System.out.println("\n========== CANONICAL COLLECTION OF LR(1) ITEMS ==========");
        for (int i = 0; i < states1.size(); i++) {
            System.out.println("I" + i + ":");
            for (String d : describe(states1.get(i))) System.out.println("    " + d);
            for (Map.Entry<String, Integer> e : transitions1.get(i).entrySet())
                System.out.println("    GOTO(I" + i + ", " + e.getKey() + ") = I" + e.getValue());
        }
        System.out.println("Number of LR(1) states: " + states1.size());
    }

    // A complete item [A -> alpha ., a] places the reduce only under a
    static boolean buildTable1() {
        action.clear(); gotoTable.clear();
        for (int i = 0; i < states1.size(); i++) { action.put(i, new LinkedHashMap<>()); gotoTable.put(i, new LinkedHashMap<>()); }
        for (int i = 0; i < states1.size(); i++) {
            for (Map.Entry<String, Integer> e : transitions1.get(i).entrySet()) {
                if (nonTerminals.contains(e.getKey())) gotoTable.get(i).put(e.getKey(), e.getValue());
                else addAction(i, e.getKey(), "S" + e.getValue());
            }
            for (LR1Item it : states1.get(i)) {
                Production p = productions.get(it.prod);
                if (it.dot < p.rhs.size()) continue;
                if (it.prod == 0) { if (it.la.equals(END)) addAction(i, END, "acc"); continue; }
                addAction(i, it.la, "r" + p.no);
            }
        }
        return detectConflicts();
    }

    static void explainExtraStates(int lr0ConflictState) {
        System.out.println("\n========== WHICH EXTRA STATES MADE THE CONFLICT DISAPPEAR ==========");
        Map<Integer, List<Integer>> byCore = new LinkedHashMap<>();
        for (int j = 0; j < states1.size(); j++) {
            int k = states.indexOf(core(states1.get(j)));
            byCore.computeIfAbsent(k, x -> new ArrayList<>()).add(j);
        }
        System.out.println("LR(0) state  ->  LR(1) states with the same core");
        for (int k = 0; k < states.size(); k++) {
            List<Integer> l = byCore.getOrDefault(k, new ArrayList<>());
            List<String> names = new ArrayList<>();
            for (int j : l) names.add("I" + j);
            System.out.printf("   I%-3d -> %-12s %s%n", k, String.join(", ", names), l.size() > 1 ? "(split by lookahead)" : "");
        }
        System.out.println("\n" + states1.size() + " - " + states.size() + " = " + (states1.size() - states.size())
                + " extra states. The split LR(1) states:");
        for (Map.Entry<Integer, List<Integer>> e : byCore.entrySet())
            if (e.getValue().size() > 1)
                for (int j : e.getValue())
                    System.out.println("   I" + j + " (core of LR(0) I" + e.getKey() + "): " + describe(states1.get(j)));

        System.out.println("\nThe LR(0)/SLR(1) conflict state was I" + lr0ConflictState + ". Its LR(1) version:");
        for (int j : byCore.get(lr0ConflictState)) {
            System.out.println("   I" + j + ": " + describe(states1.get(j)));
            for (String t : actionCols())
                if (!cell(j, t).isEmpty()) System.out.println("        ACTION[" + j + ", " + t + "] = " + cell(j, t));
        }
        List<String> extra = new ArrayList<>(), orig = new ArrayList<>();
        for (List<Integer> l : byCore.values())
            if (l.size() > 1) { orig.add("I" + l.get(0)); for (int j = 1; j < l.size(); j++) extra.add("I" + l.get(j)); }
        System.out.println("\nThe extra states are " + extra + ": copies of " + orig + " with lookahead $ only.");
        System.out.println("They are reached AFTER '=' (on the right-hand side of S -> L = R), where nothing but $ can follow.");
        System.out.println("The originals " + orig + " are used on the left of '=' and keep the lookaheads =/$.");
        System.out.println("Because the two contexts are kept in separate states, the item R -> L . in I2 carries only the");
        System.out.println("lookahead $ (that R is the whole sentence, S -> R), so r5 is placed only under $ and '=' is a pure");
        System.out.println("shift. SLR(1) mixed both contexts into FOLLOW(R) = {=, $} and therefore had the conflict.");
    }

    // Second (optional) challenge: grammar entered at run time
    static void runCustom() {
        Scanner sc = new Scanner(System.in);
        resetAll();
        System.out.println("Enter the productions, one non-terminal per line, e.g.   E -> E + T | T");
        System.out.println("Separate symbols with spaces; write eps for an epsilon alternative.");
        System.out.println("The first left-hand side is the start symbol. A blank line ends the grammar.");
        while (sc.hasNextLine()) {
            String line = sc.nextLine().trim();
            if (line.isEmpty()) break;
            String[] parts = line.split("->");
            if (parts.length != 2) { System.out.println("  ignored (no ->): " + line); continue; }
            String lhs = parts[0].trim();
            if (startSymbol == null) startSymbol = lhs;
            for (String alt : parts[1].split("\\|")) {
                alt = alt.trim();
                if (alt.equals("eps") || alt.equals(EPSILON) || alt.isEmpty()) addProduction(lhs);
                else addProduction(lhs, alt.split("\\s+"));
            }
        }
        if (productions.isEmpty()) return;
        augmentAndIdentifySymbols();
        computeFirst(); computeFollow();
        buildCanonicalCollection();
        printGrammar(); printFirstFollow(); printCollection();
        boolean lr0 = buildTable(false); printTable("LR(0)");
        boolean slr = buildTable(true);  printTable("SLR(1)");
        buildCollection1(); printCollection1();
        boolean lr1 = buildTable1();     printTable("canonical LR(1)");
        while (true) {
            System.out.print("\nEnter input string (tokens separated by spaces, blank line to quit): ");
            if (!sc.hasNextLine()) break;
            String s = sc.nextLine().trim();
            if (s.isEmpty()) break;
            if (lr0) { buildTable(false); boolean r = parse(s, "LR(0)");  System.out.println("LR(0)  : " + (r ? "ACCEPT" : "REJECT")); }
            else System.out.println("LR(0)  : not applicable (conflicts)");
            if (slr) { buildTable(true);  boolean r = parse(s, "SLR(1)"); System.out.println("SLR(1) : " + (r ? "ACCEPT" : "REJECT")); }
            else System.out.println("SLR(1) : not applicable (conflicts)");
            if (lr1) { buildTable1();     boolean r = parse(s, "LR(1)");  System.out.println("LR(1)  : " + (r ? "ACCEPT" : "REJECT")); }
            else System.out.println("LR(1)  : not applicable (conflicts)");
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--custom")) { runCustom(); return; }

        System.out.println("################ CHALLENGE : CANONICAL LR(1) ################");
        loadGrammar(challengeTask::createGrammarLR);
        printGrammar();
        printFirstFollow();

        System.out.println("\nLR(0) / SLR(1) collection: " + states.size() + " states");
        buildTable(true);
        int conflictState = conflictInfo.isEmpty() ? -1 : conflictInfo.get(0).state;
        System.out.println("SLR(1) table: " + (conflicts.isEmpty() ? "no conflict" : String.join("; ", conflicts)));

        buildCollection1();
        printCollection1();
        boolean ok = buildTable1();
        printTable("canonical LR(1)");
        System.out.println("LR(1) states: " + states1.size() + "   vs   LR(0)/SLR(1) states: " + states.size());

        if (!ok) { System.out.println("Canonical LR(1) table has conflicts: parser not run."); return; }
        String[] tests = {"id = id", "* id = id", "id", "* * id = * id", "id = id = id", "= id"};
        List<String> summary = new ArrayList<>();
        for (String t : tests) {
            boolean r = parse(t, "canonical LR(1)");
            printResult(t, r);
            summary.add(String.format("%-16s %s", t, r ? "ACCEPT" : "REJECT (step " + lastStep + ")"));
        }
        System.out.println("\n========== SUMMARY (canonical LR(1)) ==========");
        for (String s : summary) System.out.println(s);

        if (conflictState >= 0) explainExtraStates(conflictState);
    }
}