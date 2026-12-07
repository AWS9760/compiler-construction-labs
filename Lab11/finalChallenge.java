import java.util.*;

public class finalChallenge {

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

    // ================= Challenge : epsilon production  S -> a S b | epsilon =================
    static void createEpsilonGrammar() {
        startSymbol = "S";
        addProduction("S", "a", "S", "b");     // 1
        addProduction("S");                    // 2 : S -> epsilon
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

    // ================= LALR(1): merge the states that have the same core =================
    static List<Set<Item>> lalrStates = new ArrayList<>();
    static List<Map<String, Integer>> lalrTrans = new ArrayList<>();
    static List<List<Integer>> mergedFrom = new ArrayList<>();    // CLR states in each LALR state
    static int[] newIndex = new int[0];                           // CLR state -> LALR state

    static Set<String> coreOf(Set<Item> state) {
        Set<String> core = new TreeSet<>();
        for (Item it : state) core.add(it.prod() + "." + it.dot());
        return core;
    }

    static void buildLALR() {
        lalrStates.clear(); lalrTrans.clear(); mergedFrom.clear();
        List<Set<String>> cores = new ArrayList<>();
        newIndex = new int[clrStates.size()];
        for (int i = 0; i < clrStates.size(); i++) {
            Set<String> core = coreOf(clrStates.get(i));
            int j = cores.indexOf(core);
            if (j < 0) {                                         // first state with this core
                cores.add(core);
                lalrStates.add(new LinkedHashSet<>());
                mergedFrom.add(new ArrayList<>());
                j = cores.size() - 1;
            }
            lalrStates.get(j).addAll(clrStates.get(i));          // union of the lookaheads
            mergedFrom.get(j).add(i);
            newIndex[i] = j;
        }
        for (int j = 0; j < lalrStates.size(); j++) {
            Map<String, Integer> t = new LinkedHashMap<>();
            int old = mergedFrom.get(j).get(0);                  // merged states: same transitions
            for (Map.Entry<String, Integer> e : clrTrans.get(old).entrySet())
                t.put(e.getKey(), newIndex[e.getValue()]);
            lalrTrans.add(t);
        }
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

    // one parse, kept so that the CLR(1) and LALR(1) parsers can be compared
    static class Result { boolean ok; int step; String msg; List<String[]> trace; }

    static Result runWith(String text, boolean lalr, boolean show) {
        if (lalr) buildTable(lalrStates, lalrTrans, "LALR");
        else buildTable(clrStates, clrTrans, "CLR");
        boolean old = verbose;
        verbose = show;
        Result r = new Result();
        r.ok = parse(text, lalr ? "LALR(1)" : "CLR(1)");
        verbose = old;
        r.step = lastStep; r.msg = lastMessage; r.trace = new ArrayList<>(trace);
        return r;
    }

    // Challenge: replay the reductions backwards = the rightmost derivation
    static String rightmostDerivation() {
        List<String> form = new ArrayList<>(List.of(startSymbol));
        List<String> steps = new ArrayList<>();
        steps.add(startSymbol);
        for (int k = reductions.size() - 1; k >= 0; k--) {
            int p = reductions.get(k);
            int pos = -1;
            for (int i = form.size() - 1; i >= 0; i--)
                if (nonTerminals.contains(form.get(i))) { pos = i; break; }   // rightmost non-terminal
            if (pos < 0 || !form.get(pos).equals(lhs.get(p))) return "(the reductions do not form a derivation)";
            form.remove(pos);
            form.addAll(pos, rhs.get(p));
            steps.add(form.isEmpty() ? EPS : String.join(" ", form));
        }
        return String.join(" => ", steps);
    }

    static final String HAND_STAR = "S => L = R => L = L => L = id => * R = id => * L = id => * id = id";

    static void derivations() {
        System.out.println("################ CHALLENGE 1 : RIGHTMOST DERIVATION ################");
        loadGrammar(finalChallenge::createGrammar);
        printGrammar();
        buildTable(clrStates, clrTrans, "CLR");
        for (String s : new String[]{"id = id", "* id = id"}) {
            boolean ok = parse(s, "CLR(1)");
            printResult(s, ok);
            if (ok) {
                List<String> names = new ArrayList<>();
                for (int p : reductions) names.add(lhs.get(p) + " -> " + bodyText(rhs.get(p)));
                System.out.println("Reductions in order : " + names);
                String d = rightmostDerivation();
                System.out.println("Rightmost derivation: " + d);
                if (s.equals("* id = id"))
                    System.out.println("Hand check          : " + HAND_STAR + (d.equals(HAND_STAR) ? "  -> match" : "  -> DIFFERENT"));
            }
        }
    }

    static void epsilon() {
        System.out.println("\n################ CHALLENGE 2 : EPSILON PRODUCTION  S -> a S b | " + EPS + " ################");
        loadGrammar(finalChallenge::createEpsilonGrammar);
        buildLALR();
        printGrammar();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        printCollection("LALR(1) STATES (MERGED BY CORE)", lalrStates, lalrTrans, mergedFrom);
        int epsProd = -1;
        for (int p = 1; p < lhs.size(); p++) if (rhs.get(p).isEmpty()) epsProd = p;

        String[] names = {"CLR", "LALR"};
        for (String mode : names) {
            boolean lalr = mode.equals("LALR");
            buildTable(lalr ? lalrStates : clrStates, lalr ? lalrTrans : clrTrans, mode);
            printTable(mode + "(1) PARSING TABLE", action.size());
            List<String> cells = new ArrayList<>();
            for (int i = 0; i < action.size(); i++)
                for (String t : terminals) if (cell(i, t).equals("R" + epsProd)) cells.add("(" + i + ", " + t + ")");
            System.out.println(action.size() + " states, " + conflictLog.size() + " conflicts. Cells with R" + epsProd
                    + " (S -> " + EPS + "): " + cells);
        }

        System.out.println("\n---------- Parsing with both tables ----------");
        String[] inputs = {"a a b b", "", "a b b"};
        List<String> sum = new ArrayList<>();
        for (String s : inputs) {
            Result c = runWith(s, false, true);
            printResult(s, c.ok);
            if (c.ok) System.out.println("Rightmost derivation: " + rightmostDerivation());
            Result l = runWith(s, true, true);
            printResult(s, l.ok);
            sum.add(String.format("%-10s CLR(1): %-22s LALR(1): %s", "\"" + s + "\"",
                    c.ok ? "ACCEPT" : "REJECT at step " + c.step, l.ok ? "ACCEPT" : "REJECT at step " + l.step));
        }
        System.out.println("\n========== SUMMARY ==========");
        for (String s : sum) System.out.println(s);
        Result c = runWith("a b b", false, false), l = runWith("a b b", true, false);
        System.out.println("\"a b b\": LALR(1) rejects at step " + l.step + ", CLR(1) at step " + c.step
                + " -> " + (l.step - c.step) + " step(s) later.");
        for (String[] r : l.trace) if (Integer.parseInt(r[0]) >= c.step && r[3].startsWith("Reduce"))
            System.out.println("   extra LALR(1) step " + r[0] + ": " + r[3] + " (state " + r[4] + ", symbol " + r[5] + ")");
        System.out.println("\nHow S -> " + EPS + " is reduced: the body is empty, so the parser pops 2 x |" + EPS + "| = 0 entries.");
        System.out.println("It then pushes S and GOTO[top, S] on top of the current state; the input does not move. In the");
        System.out.println("trace the stack simply grows by \"S n\" in a reduce step, e.g. 0 a 2 a 4 -> 0 a 2 a 4 S 6 at step 3 of a a b b.");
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
            String head = parts[0].trim();
            if (startSymbol == null) startSymbol = head;
            for (String alt : parts[1].split("\\|")) {
                alt = alt.trim();
                if (alt.isEmpty() || alt.equals("eps") || alt.equals(EPS)) addProduction(head);
                else addProduction(head, alt.split("\\s+"));
            }
        }
        if (lhs.isEmpty()) return;
        augment(); identifySymbols(); computeFirstFollow(); buildCollection(); buildLALR();
        printGrammar(); printFirst();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        buildTable(clrStates, clrTrans, "CLR");      printTable("CLR(1) PARSING TABLE", clrStates.size());
        int clr = conflictLog.size();
        printCollection("LALR(1) STATES (MERGED BY CORE)", lalrStates, lalrTrans, mergedFrom);
        buildTable(lalrStates, lalrTrans, "LALR");   printTable("LALR(1) PARSING TABLE", lalrStates.size());
        int lalr = conflictLog.size();
        buildTable(lalrStates, lalrTrans, "SLR");
        System.out.printf("%nSLR(1): %d states, %d conflicts | LALR(1): %d states, %d conflicts | CLR(1): %d states, %d conflicts%n",
                lalrStates.size(), conflictLog.size(), lalrStates.size(), lalr, clrStates.size(), clr);
        while (true) {
            System.out.print("\nEnter input string (tokens separated by spaces, blank line to quit): ");
            if (!sc.hasNextLine()) break;
            String s = sc.nextLine();
            if (s.trim().isEmpty()) break;
            Result c = runWith(s, false, true);
            System.out.println("CLR(1)  : " + (c.ok ? "ACCEPT   " + rightmostDerivation() : "REJECT"));
            Result l = runWith(s, true, true);
            System.out.println("LALR(1) : " + (l.ok ? "ACCEPT" : "REJECT"));
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--custom")) { runCustom(); return; }
        derivations();
        epsilon();
    }
}