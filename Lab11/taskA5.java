import java.util.*;

public class taskA5 {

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

    // ================= Worked-example grammar :  S -> A A ;  A -> a A | b =================
    static void createWorkedGrammar() {
        startSymbol = "S";
        addProduction("S", "A", "A");          // 1
        addProduction("A", "a", "A");          // 2
        addProduction("A", "b");               // 3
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

    // ================= Canonical collection of LR(1) items =================
    // An LR(1) item is an LR(0) item plus ONE lookahead terminal
    record Item(int prod, int dot, String look) {}

    static List<Set<Item>> clrStates = new ArrayList<>();
    static List<Map<String, Integer>> clrTrans = new ArrayList<>();

    static String symbolAfterDot(Item it) {
        List<String> body = rhs.get(it.prod());
        return it.dot() < body.size() ? body.get(it.dot()) : null;
    }

    static boolean isComplete(Item it) { return it.dot() == rhs.get(it.prod()).size(); }

    // closure: for [A -> alpha . B beta, a] add [B -> . gamma, b] for every b in FIRST(beta a)
    static Set<Item> closure(Set<Item> kernel) {
        Set<Item> result = new LinkedHashSet<>(kernel);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Item it : new ArrayList<>(result)) {
                String b = symbolAfterDot(it);
                if (b == null || !nonTerminals.contains(b)) continue;
                List<String> body = rhs.get(it.prod());
                List<String> beta = body.subList(it.dot() + 1, body.size());
                Set<String> lookaheads = firstOfString(beta, it.look());
                for (int p = 0; p < lhs.size(); p++)
                    if (lhs.get(p).equals(b))
                        for (String la : lookaheads)
                            if (result.add(new Item(p, 0, la))) changed = true;
            }
        }
        return result;
    }

    // GOTO: move the dot over x, keep the lookahead, take the closure
    static Set<Item> gotoSet(Set<Item> state, String x) {
        Set<Item> kernel = new LinkedHashSet<>();
        for (Item it : state)
            if (x.equals(symbolAfterDot(it)))
                kernel.add(new Item(it.prod(), it.dot() + 1, it.look()));   // lookahead unchanged
        return kernel.isEmpty() ? kernel : closure(kernel);
    }

    static void buildCollection() {
        clrStates.clear(); clrTrans.clear();
        Set<Item> start = new LinkedHashSet<>();
        start.add(new Item(0, 0, END));                     // [S' -> . S, $]
        clrStates.add(closure(start));
        clrTrans.add(new LinkedHashMap<>());
        for (int i = 0; i < clrStates.size(); i++)
            for (String x : symbols()) {
                Set<Item> target = gotoSet(clrStates.get(i), x);
                if (target.isEmpty()) continue;
                int j = clrStates.indexOf(target);
                if (j < 0) {
                    clrStates.add(target);
                    clrTrans.add(new LinkedHashMap<>());
                    j = clrStates.size() - 1;
                }
                clrTrans.get(i).put(x, j);
            }
    }

    static String itemText(int prod, int dot) {
        List<String> body = rhs.get(prod);
        StringBuilder sb = new StringBuilder(lhs.get(prod) + " ->");
        for (int k = 0; k <= body.size(); k++) {
            if (k == dot) sb.append(" " + DOT);
            if (k < body.size()) sb.append(" ").append(body.get(k));
        }
        return sb.toString();
    }

    // lookaheads of every core of a state, joined by |, in the order of the terminals
    static Map<String, String> lookaheadsByCore(Set<Item> state) {
        List<String> order = new ArrayList<>(terminals);
        Map<String, TreeSet<Integer>> byCore = new LinkedHashMap<>();
        for (Item it : state)
            byCore.computeIfAbsent(itemText(it.prod(), it.dot()), k -> new TreeSet<>()).add(order.indexOf(it.look()));
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, TreeSet<Integer>> e : byCore.entrySet()) {
            StringBuilder las = new StringBuilder();
            for (int idx : e.getValue()) las.append(las.length() == 0 ? "" : "|").append(order.get(idx));
            out.put(e.getKey(), las.toString());
        }
        return out;
    }

    // Items with the same core are printed once, with their lookaheads joined by |
    static void printCollection(String title, List<Set<Item>> sts, List<Map<String, Integer>> trans,
                                List<List<Integer>> merged) {
        System.out.println("\n========== " + title + " ==========");
        for (int i = 0; i < sts.size(); i++) {
            String note = (merged != null && merged.get(i).size() > 1)
                    ? "   (merged from CLR(1) states " + merged.get(i) + ")" : "";
            System.out.println("I" + i + ":" + note);
            for (Map.Entry<String, String> e : lookaheadsByCore(sts.get(i)).entrySet())
                System.out.println("    " + e.getKey() + " , " + e.getValue());
            for (Map.Entry<String, Integer> e : trans.get(i).entrySet())
                System.out.println("    GOTO(I" + i + ", " + e.getKey() + ") = I" + e.getValue());
        }
        System.out.println("Number of states: " + sts.size());
    }

    // the same state written with '.' and one entry per lookahead, used to compare with hand data
    static Set<String> itemKeys(Set<Item> state) {
        Set<String> s = new TreeSet<>();
        for (Item it : state) s.add(itemText(it.prod(), it.dot()).replace(DOT, ".") + " , " + it.look());
        return s;
    }

    // hand data are written like "L -> . * R , =|$" : expand the | into separate items
    static Set<String> handKeys(String[] items) {
        Set<String> s = new TreeSet<>();
        for (String h : items) {
            int c = h.lastIndexOf(" , ");
            for (String la : h.substring(c + 3).split("\\|")) s.add(h.substring(0, c) + " , " + la);
        }
        return s;
    }

    // ================= Parsing tables =================
    static List<Map<String, String>> action = new ArrayList<>();      // S3, R2, acc
    static List<Map<String, Integer>> gotoTable = new ArrayList<>();  // state -> state
    static List<String> conflictLog = new ArrayList<>();
    static List<String[]> conflictCells = new ArrayList<>();          // {state, symbol}

    // mode "CLR"  : reduce only under the lookahead of the item
    // mode "LALR" : same rule, but on the merged states
    // mode "SLR"  : reduce under FOLLOW of the left-hand side (comparison only)
    static void buildTable(List<Set<Item>> sts, List<Map<String, Integer>> trans, String mode) {
        action.clear(); gotoTable.clear(); conflictLog.clear(); conflictCells.clear();
        for (int i = 0; i < sts.size(); i++) {
            action.add(new LinkedHashMap<>());
            gotoTable.add(new LinkedHashMap<>());
        }
        for (int i = 0; i < sts.size(); i++)
            for (Item it : sts.get(i)) {
                String x = symbolAfterDot(it);
                if (x != null) {
                    int j = trans.get(i).get(x);
                    if (terminals.contains(x)) put(i, x, "S" + j);           // Rule 1
                    else gotoTable.get(i).put(x, j);                        // Rule 4
                } else if (it.prod() == 0) {
                    put(i, END, "acc");                                     // Rule 3
                } else if (mode.equals("SLR")) {
                    for (String a : follow.get(lhs.get(it.prod()))) put(i, a, "R" + it.prod());
                } else {
                    put(i, it.look(), "R" + it.prod());                     // Rule 2
                }
            }
    }

    static void put(int state, String symbol, String entry) {
        String old = action.get(state).get(symbol);
        if (old == null) {
            action.get(state).put(symbol, entry);
        } else if (!Arrays.asList(old.split("/")).contains(entry)) {
            action.get(state).put(symbol, old + "/" + entry);
            conflictLog.add("state " + state + ", symbol " + symbol + " : " + old + "/" + entry);
            conflictCells.add(new String[]{"" + state, symbol});
        }
    }

    static String cell(int state, String t) { return action.get(state).getOrDefault(t, ""); }

    static int countBlanks() {
        int n = 0;
        for (int i = 0; i < action.size(); i++) for (String t : terminals) if (cell(i, t).isEmpty()) n++;
        return n;
    }

    static List<Map<String, String>> copyAction() {
        List<Map<String, String>> c = new ArrayList<>();
        for (Map<String, String> m : action) c.add(new LinkedHashMap<>(m));
        return c;
    }

    static void printTable(String title, int count) {
        System.out.println("\n========== " + title + " ==========");
        List<String> nts = new ArrayList<>();
        for (String n : nonTerminals) if (!n.equals(lhs.get(0))) nts.add(n);
        StringBuilder head = new StringBuilder(String.format("%-7s", "State"));
        for (String t : terminals) head.append(String.format("%-9s", t));
        for (String n : nts) head.append(String.format("%-6s", n));
        System.out.println(head);
        for (int i = 0; i < count; i++) {
            StringBuilder row = new StringBuilder(String.format("%-7s", i));
            for (String t : terminals)
                row.append(String.format("%-9s", action.get(i).getOrDefault(t, "-")));
            for (String n : nts) {
                Integer g = gotoTable.get(i).get(n);
                row.append(String.format("%-6s", g == null ? "-" : g));
            }
            System.out.println(row);
        }
        System.out.println("Blank ACTION cells: " + countBlanks());
        if (conflictLog.isEmpty()) System.out.println("No conflicts.");
        else {
            System.out.println("CONFLICTS (" + conflictLog.size() + "):");
            for (String c : conflictLog) System.out.println("  " + c);
        }
    }

    // ================= Shift-reduce parser (the same for every LR parser) =================
    static boolean verbose = true;
    static int lastStep;
    static String lastMessage = "";
    static List<String[]> trace = new ArrayList<>();      // {step, stack, input, action, state, symbol}
    static List<Integer> reductions = new ArrayList<>();  // production numbers, in the order reduced

    static boolean parse(String input, String name) {
        trace.clear(); reductions.clear();
        if (verbose) System.out.println("\n========== PARSING TRACE (" + name + ") : \"" + input + "\" ==========");
        if (!conflictLog.isEmpty()) {
            lastStep = 0;
            lastMessage = "The table has " + conflictLog.size()
                    + " conflict(s): the grammar is not " + name + ". Parsing refused.";
            System.out.println(lastMessage);
            return false;
        }
        List<String> tokens = new ArrayList<>();
        if (!input.trim().isEmpty())
            tokens.addAll(Arrays.asList(input.trim().split("\\s+")));
        tokens.add(END);

        List<String> stack = new ArrayList<>();
        stack.add("0");
        int ip = 0, step = 1;
        if (verbose) System.out.printf("%-5s %-32s %-22s %s%n", "Step", "Stack", "Input", "Action");
        while (true) {
            int state = Integer.parseInt(stack.get(stack.size() - 1));
            String a = tokens.get(ip);
            String entry = terminals.contains(a) ? action.get(state).get(a) : null;
            String stackText = String.join(" ", stack);
            String inputText = String.join(" ", tokens.subList(ip, tokens.size()));
            String act;
            boolean done = false, ok = false;
            if (entry == null) {
                act = terminals.contains(a) ? "ERROR: no action for state " + state + " and symbol " + a
                                            : "ERROR: unknown symbol " + a;
                done = true;
            } else if (entry.equals("acc")) {
                act = "ACCEPT";
                done = true;
                ok = true;
            } else if (entry.charAt(0) == 'S') {                    // SHIFT
                int j = Integer.parseInt(entry.substring(1));
                stack.add(a);
                stack.add(String.valueOf(j));
                ip++;
                act = "Shift " + j;
            } else {                                                // REDUCE (ip does not move)
                int p = Integer.parseInt(entry.substring(1));
                for (int k = 0; k < 2 * rhs.get(p).size(); k++)
                    stack.remove(stack.size() - 1);
                int top = Integer.parseInt(stack.get(stack.size() - 1));
                Integer g = gotoTable.get(top).get(lhs.get(p));
                if (g == null) {
                    act = "ERROR: no GOTO[" + top + ", " + lhs.get(p) + "]";
                    done = true;
                } else {
                    stack.add(lhs.get(p));
                    stack.add(String.valueOf(g));
                    reductions.add(p);
                    act = "Reduce " + p + ": " + lhs.get(p) + " -> " + bodyText(rhs.get(p));
                }
            }
            trace.add(new String[]{"" + step, stackText, inputText, act, "" + state, a});
            if (verbose) System.out.printf("%-5d %-32s %-22s %s%n", step, stackText, inputText, act);
            if (done) {
                lastStep = step;
                lastMessage = act;
                return ok;
            }
            step++;
        }
    }

    static void printResult(String input, boolean ok) {
        System.out.println("Result for \"" + input + "\" : " + (ok ? "ACCEPT" : "REJECT / SYNTAX ERROR at step " + lastStep));
    }

    static int compareTrace(String[][] hand) {
        int diff = 0;
        for (int i = 0; i < Math.max(trace.size(), hand.length); i++) {
            if (i >= trace.size() || i >= hand.length) { diff++; System.out.println("Step " + (i + 1) + " exists in only one trace"); continue; }
            String[] p = trace.get(i), h = hand[i];
            boolean same = p[1].equals(h[0]) && p[2].equals(h[1]) && p[3].equals(h[2]);
            if (!same) { diff++; System.out.println("Step " + p[0] + " DIFFERENT: program [" + p[1] + " | " + p[2] + " | " + p[3] + "]"); }
        }
        System.out.println(diff == 0 ? "All " + hand.length + " steps match the hand trace." : diff + " step(s) differ from the hand trace.");
        return diff;
    }

    static void resetAll() {
        lhs.clear(); rhs.clear(); nonTerminals.clear(); terminals.clear(); startSymbol = null;
        first.clear(); follow.clear(); nullable.clear();
        clrStates.clear(); clrTrans.clear();
        action.clear(); gotoTable.clear(); conflictLog.clear(); conflictCells.clear();
    }

    // reset, enter a grammar, augment it, find the symbols, FIRST/FOLLOW and the CLR(1) collection
    static void loadGrammar(Runnable createGrammar) {
        resetAll();
        createGrammar.run();
        augment();
        identifySymbols();
        computeFirstFollow();
        buildCollection();
    }

    /*
     * HAND TRACE of  * id = id  with the CLR(1) table (done on paper before running):
     * Step  Stack                  Input          Action
     * 1     0                      * id = id $    Shift 4
     * 2     0 * 4                  id = id $      Shift 5
     * 3     0 * 4 id 5             = id $         Reduce 4: L -> id
     * 4     0 * 4 L 7              = id $         Reduce 5: R -> L
     * 5     0 * 4 R 8              = id $         Reduce 3: L -> * R
     * 6     0 L 2                  = id $         Shift 6
     * 7     0 L 2 = 6              id $           Shift 12
     * 8     0 L 2 = 6 id 12        $              Reduce 4: L -> id
     * 9     0 L 2 = 6 L 9          $              Reduce 5: R -> L
     * 10    0 L 2 = 6 R 10         $              Reduce 1: S -> L = R
     * 11    0 S 1                  $              ACCEPT
     */
    static final String[][] HAND_STAR = {
        {"0", "* id = id $", "Shift 4"},
        {"0 * 4", "id = id $", "Shift 5"},
        {"0 * 4 id 5", "= id $", "Reduce 4: L -> id"},
        {"0 * 4 L 7", "= id $", "Reduce 5: R -> L"},
        {"0 * 4 R 8", "= id $", "Reduce 3: L -> * R"},
        {"0 L 2", "= id $", "Shift 6"},
        {"0 L 2 = 6", "id $", "Shift 12"},
        {"0 L 2 = 6 id 12", "$", "Reduce 4: L -> id"},
        {"0 L 2 = 6 L 9", "$", "Reduce 5: R -> L"},
        {"0 L 2 = 6 R 10", "$", "Reduce 1: S -> L = R"},
        {"0 S 1", "$", "ACCEPT"},
    };

    /*
     * HAND TRACE of  a a b b  (worked-example grammar, CLR(1) table):
     * Step  Stack                  Input          Action
     * 1     0                      a a b b $      Shift 3
     * 2     0 a 3                  a b b $        Shift 3
     * 3     0 a 3 a 3              b b $          Shift 4
     * 4     0 a 3 a 3 b 4          b $            Reduce 3: A -> b
     * 5     0 a 3 a 3 A 8          b $            Reduce 2: A -> a A
     * 6     0 a 3 A 8              b $            Reduce 2: A -> a A
     * 7     0 A 2                  b $            Shift 7
     * 8     0 A 2 b 7              $              Reduce 3: A -> b
     * 9     0 A 2 A 5              $              Reduce 1: S -> A A
     * 10    0 S 1                  $              ACCEPT
     */
    static final String[][] HAND_AABB = {
        {"0", "a a b b $", "Shift 3"},
        {"0 a 3", "a b b $", "Shift 3"},
        {"0 a 3 a 3", "b b $", "Shift 4"},
        {"0 a 3 a 3 b 4", "b $", "Reduce 3: A -> b"},
        {"0 a 3 a 3 A 8", "b $", "Reduce 2: A -> a A"},
        {"0 a 3 A 8", "b $", "Reduce 2: A -> a A"},
        {"0 A 2", "b $", "Shift 7"},
        {"0 A 2 b 7", "$", "Reduce 3: A -> b"},
        {"0 A 2 A 5", "$", "Reduce 1: S -> A A"},
        {"0 S 1", "$", "ACCEPT"},
    };

    static List<String> summary = new ArrayList<>();

    static void run(String grammar, String input) {
        boolean ok = parse(input, "CLR(1)");
        printResult(input, ok);
        summary.add(String.format("%-10s %-14s %-8s %s", grammar, input, ok ? "ACCEPT" : "REJECT",
                ok ? "(" + lastStep + " steps)" : "rejected at step " + lastStep + ": " + lastMessage));
    }

    public static void main(String[] args) {
        System.out.println("################ TASK A5 : PARSE WITH THE CLR(1) TABLE ################");
        loadGrammar(taskA5::createGrammar);
        printGrammar();
        buildTable(clrStates, clrTrans, "CLR");
        printTable("CLR(1) PARSING TABLE", clrStates.size());

        run("L = R", "id = id");
        run("L = R", "* id = id");
        System.out.println("\n---------- program trace vs hand trace (* id = id) ----------");
        compareTrace(HAND_STAR);
        run("L = R", "id = = id");
        run("L = R", "id id");
        run("L = R", "id =");

        System.out.println("\n################ WORKED-EXAMPLE GRAMMAR (temporary switch) ################");
        loadGrammar(taskA5::createWorkedGrammar);
        printGrammar();
        buildTable(clrStates, clrTrans, "CLR");
        printTable("CLR(1) PARSING TABLE", clrStates.size());
        run("S -> A A", "a b b");
        run("S -> A A", "a a b b");
        System.out.println("\n---------- program trace vs hand trace (a a b b) ----------");
        compareTrace(HAND_AABB);
        run("S -> A A", "a b a");
        run("S -> A A", "b b b");

        System.out.println("\n========== SUMMARY (CLR(1) parser) ==========");
        System.out.printf("%-10s %-14s %-8s %s%n", "Grammar", "Input", "Result", "Where");
        for (String s : summary) System.out.println(s);

        // back to the lab grammar for more inputs from the keyboard
        loadGrammar(taskA5::createGrammar);
        buildTable(clrStates, clrTrans, "CLR");
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print("\nEnter input string for S -> L = R | R (tokens separated by spaces, blank line to quit): ");
            if (!sc.hasNextLine()) break;
            String s = sc.nextLine().trim();
            if (s.isEmpty()) break;
            printResult(s, parse(s, "CLR(1)"));
        }
    }
}