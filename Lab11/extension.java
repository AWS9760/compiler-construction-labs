import java.util.*;

public class extension {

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

    // ================= Extension Part 1 : ambiguous  E -> E + E | id =================
    static void createAmbiguousGrammar() {
        startSymbol = "E";
        addProduction("E", "E", "+", "E");     // 1
        addProduction("E", "id");              // 2
    }

    // ================= Extension Part 1 : left associative  E -> E + T | T ; T -> id =================
    static void createLeftAssocGrammar() {
        startSymbol = "E";
        addProduction("E", "E", "+", "T");     // 1
        addProduction("E", "T");               // 2
        addProduction("T", "id");              // 3
    }

    // ================= Extension Part 2 : CLR(1) but not LALR(1) =================
    static void createNotLALRGrammar() {
        startSymbol = "S";
        addProduction("S", "a", "A", "d");     // 1
        addProduction("S", "b", "B", "d");     // 2
        addProduction("S", "a", "B", "e");     // 3
        addProduction("S", "b", "A", "e");     // 4
        addProduction("A", "c");               // 5
        addProduction("B", "c");               // 6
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

    static void part1() {
        System.out.println("################ EXTENSION PART 1 : NOT CLR(1) ################");
        loadGrammar(extension::createAmbiguousGrammar);
        printGrammar();
        printFirst();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        buildTable(clrStates, clrTrans, "CLR");
        printTable("CLR(1) PARSING TABLE", clrStates.size());
        parse("id + id + id", "CLR(1)");

        System.out.println("\n---------- Why the lookahead cannot help ----------");
        for (String[] c : new ArrayList<>(conflictCells)) {
            int s = Integer.parseInt(c[0]);
            System.out.println("State " + s + ", column " + c[1] + " = " + cell(s, c[1]) + ". Items:");
            for (Map.Entry<String, String> e : lookaheadsByCore(clrStates.get(s)).entrySet())
                System.out.println("    " + e.getKey() + " , " + e.getValue());
        }
        System.out.println("[E -> E + E " + DOT + ", $|+] says: reduce if the next symbol is + (or $).");
        System.out.println("[E -> E " + DOT + " + E, $|+] says: shift the next + .");
        System.out.println("'+' is a valid lookahead of both items, so neither choice can be preferred. The cause is the");
        System.out.println("AMBIGUITY of the grammar, not the table: id + id + id has two parse trees");
        System.out.println();
        System.out.println("            E                         E");
        System.out.println("          / | \\                     / | \\");
        System.out.println("         E  +  E                   E  +  E");
        System.out.println("       / | \\   |                   |   / | \\");
        System.out.println("      E  +  E  id                 id  E  +  E");
        System.out.println("      |     |                         |     |");
        System.out.println("     id    id                        id    id");
        System.out.println("   (id + id) + id                 id + (id + id)");
        System.out.println("   = reduce first                 = shift first");
        System.out.println("No LR parser can choose without an extra rule on the associativity of + (e.g. %left '+' in yacc).");

        System.out.println("\n---------- Left-associative rewrite :  E -> E + T | T ,  T -> id ----------");
        loadGrammar(extension::createLeftAssocGrammar);
        printGrammar();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        buildTable(clrStates, clrTrans, "CLR");
        printTable("CLR(1) PARSING TABLE", clrStates.size());
        boolean ok = parse("id + id + id", "CLR(1)");
        printResult("id + id + id", ok);
        for (String[] r : trace)
            if (r[3].contains("E -> E + T")) {
                boolean firstPlus = r[2].contains("+");
                System.out.println("=> The first reduction by E -> E + T happens at step " + r[0] + " while the input is still \""
                        + r[2] + "\": the " + (firstPlus ? "FIRST (leftmost)" : "LAST (rightmost)") + " + is reduced first,"
                        + " i.e. (id + id) + id.");
                break;
            }
    }

    static void part2() {
        System.out.println("\n################ EXTENSION PART 2 : CLR(1) BUT NOT LALR(1) ################");
        loadGrammar(extension::createNotLALRGrammar);
        printGrammar();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        buildTable(clrStates, clrTrans, "CLR");
        printTable("CLR(1) PARSING TABLE", clrStates.size());
        for (String s : new String[]{"a c d", "b c d", "a c e", "b c e"}) printResult(s, parse(s, "CLR(1)"));

        buildLALR();
        printCollection("LALR(1) STATES (MERGED BY CORE)", lalrStates, lalrTrans, mergedFrom);
        buildTable(lalrStates, lalrTrans, "LALR");
        printTable("LALR(1) PARSING TABLE", lalrStates.size());
        parse("a c d", "LALR(1)");

        System.out.println("\n---------- The two CLR(1) states with A -> c " + DOT + " and B -> c " + DOT + " ----------");
        List<Integer> withC = new ArrayList<>();
        for (int i = 0; i < clrStates.size(); i++) {
            Map<String, String> m = lookaheadsByCore(clrStates.get(i));
            if (m.containsKey("A -> c " + DOT) && m.containsKey("B -> c " + DOT)) {
                withC.add(i);
                System.out.println("CLR(1) state I" + i + ":  A -> c " + DOT + " , " + m.get("A -> c " + DOT)
                        + "     B -> c " + DOT + " , " + m.get("B -> c " + DOT));
            }
        }
        int j = newIndex[withC.get(0)];
        Map<String, String> u = lookaheadsByCore(lalrStates.get(j));
        System.out.println("Merged LALR(1) state I" + j + ":  A -> c " + DOT + " , " + u.get("A -> c " + DOT)
                + "     B -> c " + DOT + " , " + u.get("B -> c " + DOT));
        for (String t : terminals)
            if (cell(j, t).contains("/")) System.out.println("  ACTION[" + j + ", " + t + "] = " + cell(j, t) + "  (reduce/reduce)");
        System.out.println("After 'a c' the next symbol decides: d means A (S -> a A d), e means B (S -> a B e).");
        System.out.println("After 'b c' it is the other way round. Each CLR(1) state knows which prefix it came from;");
        System.out.println("the merged state has forgotten it, so both reductions are possible under d and under e.");

        System.out.println("\nFOLLOW sets:");
        printFollow();
        System.out.println("FOLLOW(A) = FOLLOW(B) = {d, e}: SLR(1) would put R5 and R6 under both d and e as well, so it has the");
        System.out.println("same reduce/reduce conflicts and cannot do better than LALR(1) here.");
        System.out.println("\nWhy a conflict created by merging is always reduce/reduce: shift entries depend only on the core,");
        System.out.println("and merged states share the core. If the merged state had [A -> alpha " + DOT + ", x] and a shift on x, the");
        System.out.println("CLR(1) state that gave the reduce item has the same shift item too, so the conflict would already");
        System.out.println("exist in CLR(1). Only the union of lookaheads of two COMPLETED items can create a new collision.");
    }

    public static void main(String[] args) {
        part1();
        part2();
    }
}