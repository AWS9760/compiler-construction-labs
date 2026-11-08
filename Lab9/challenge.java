import java.util.*;

public class challenge {

    static final String EPSILON = "ε";   // epsilon
    static final String END = "$";
    static final String NT = "E";             // the only non-terminal

    // ---------- Grammar data ----------
    static List<List<String>> productions = new ArrayList<>();   // bodies of E -> ...
    static Set<String> terminals = new LinkedHashSet<>();        // includes $
    static Map<String, Integer> level = new LinkedHashMap<>();   // operator precedence level
    static Map<String, Character> assoc = new LinkedHashMap<>(); // 'L', 'R' (or 'P' = prefix/unary)
    static String operand = null;
    static boolean hasParens = false;

    // =====================================================================
    // TASK A1 : Store the grammar (no ORT entries are typed anywhere)
    // =====================================================================
    static void createGrammar() {
        addProduction("E", "-", "E");     // E -> E - E
        addProduction("E", "/", "E");     // E -> E / E
        addProduction("E", "^", "E");     // E -> E ^ E
        addProduction("(", "E", ")");     // E -> ( E )
        addProduction("num");             // E -> num

        declareOperator("-", 1, 'L');     // lowest precedence, left associative
        declareOperator("/", 2, 'L');     // middle precedence, left associative
        declareOperator("^", 3, 'R');     // highest precedence, RIGHT associative
    }

    // addProduction("E", "-", "E") stores the body of E -> E - E
    static void addProduction(String... body) {
        productions.add(Arrays.asList(body));
    }

    static void declareOperator(String op, int lvl, char assocType) {
        level.put(op, lvl);
        assoc.put(op, assocType);
    }

    static void printGrammar() {
        System.out.println("========== GRAMMAR ==========");
        List<String> alts = new ArrayList<>();
        for (List<String> body : productions) alts.add(String.join(" ", body));
        System.out.println(NT + " -> " + String.join(" | ", alts));
        System.out.println("\nOperator  Level  Associativity");
        for (String op : level.keySet()) {
            char c = assoc.get(op);
            String as = c == 'L' ? "Left" : (c == 'R' ? "Right" : "Prefix (unary)");
            System.out.printf("%-9s %-6d %s%n", op, level.get(op), as);
        }
    }

    // =====================================================================
    // TASK A2 : Identify symbols automatically and check the grammar
    // =====================================================================
    static void identifyTerminals() {
        Set<String> raw = new LinkedHashSet<>();
        for (List<String> body : productions)
            for (String s : body)
                if (!s.equals(NT) && !s.equals(EPSILON)) raw.add(s);

        // The operand is the terminal that forms a production body on its own (E -> num)
        operand = null;
        for (List<String> body : productions)
            if (body.size() == 1 && !body.get(0).equals(NT) && !body.get(0).equals(EPSILON))
                operand = body.get(0);

        // Order used for printing: operand, operators, other terminals ( ), then $ last
        terminals.clear();
        if (operand != null) terminals.add(operand);
        for (String op : level.keySet()) if (raw.contains(op)) terminals.add(op);
        terminals.addAll(raw);
        terminals.add(END);
        hasParens = terminals.contains("(") && terminals.contains(")");

        System.out.println("\n========== SYMBOLS ==========");
        System.out.println("Non-terminal : " + NT);
        System.out.println("Operand      : " + operand);
        System.out.println("Operators    : " + String.join(" ", level.keySet()));
        System.out.println("Parentheses  : " + (hasParens ? "yes" : "no"));
        System.out.println("Terminals    : " + String.join(" ", terminals));
    }

    // Rule 1: no two adjacent non-terminals.  Rule 2: no epsilon production.
    static boolean checkOperatorGrammar() {
        System.out.println("\n========== OPERATOR GRAMMAR CHECK ==========");
        boolean ok = true;
        for (List<String> body : productions) {
            if (body.contains(EPSILON)) {
                System.out.println("NOT an operator grammar: epsilon production E -> " + body);
                ok = false;
            }
            for (int i = 0; i + 1 < body.size(); i++)
                if (body.get(i).equals(NT) && body.get(i + 1).equals(NT)) {
                    System.out.println("NOT an operator grammar: adjacent E E in E -> " + body);
                    ok = false;
                }
        }
        for (String t : terminals)
            if (!t.equals(END) && !level.containsKey(t) && !t.equals(operand)
                    && !t.equals("(") && !t.equals(")")) {
                System.out.println("No precedence declared for terminal " + t);
                ok = false;
            }
        if (ok) {
            System.out.println("Rule 1 (no two adjacent non-terminals) : satisfied");
            System.out.println("Rule 2 (no epsilon-production)         : satisfied");
            System.out.println("Every terminal has a precedence (or is operand / parenthesis)");
        }
        System.out.println(ok ? "Grammar is an operator grammar." : "Fix the grammar first.");
        return ok;
    }

    // =====================================================================
    // TASK A3 : Build the ORT from precedence + associativity (not hard-coded)
    // =====================================================================
    static Map<String, Map<String, String>> ort = new LinkedHashMap<>();

    static void setRel(String a, String b, String r) { ort.get(a).put(b, r); }

    static void buildORT() {
        ort.clear();
        for (String a : terminals) {
            ort.put(a, new LinkedHashMap<>());
            for (String b : terminals) ort.get(a).put(b, "");
        }
        // Rules 3 & 4: operator against operator (precedence, then associativity)
        for (String a : level.keySet())
            for (String b : level.keySet()) {
                if (level.get(a) > level.get(b)) setRel(a, b, ">");
                else if (level.get(a) < level.get(b)) setRel(a, b, "<");
                else setRel(a, b, assoc.get(a) == 'L' ? ">" : "<");   // ^ < ^ (right assoc)
            }
        // Rules 1 & 2: operand and $ against operators
        for (String op : level.keySet()) {
            setRel(operand, op, ">");  setRel(op, operand, "<");
            setRel(END, op, "<");      setRel(op, END, ">");
        }
        setRel(operand, END, ">");  setRel(END, operand, "<");
        // Parenthesis rules
        if (hasParens) {
            for (String op : level.keySet()) {
                setRel(op, "(", "<");  setRel("(", op, "<");     // theta < (    ( < theta
                setRel(op, ")", ">");  setRel(")", op, ">");     // theta > )    ) > theta
            }
            setRel("(", operand, "<");  setRel(operand, ")", ">");
            setRel("(", "(", "<");      setRel(")", ")", ">");
            setRel("(", ")", "=");
            setRel(END, "(", "<");      setRel(")", END, ">");
        }
        // Rule 5: $ meets $
        setRel(END, END, "acc");
    }

    static void printKeyRelations() {
        System.out.println("\n========== KEY RELATIONS PRODUCED BY buildORT() ==========");
        String[][] keys = {{"^", "^", "right associative -> shift first"},
                           {"/", "/", "left associative  -> reduce first"},
                           {"-", "-", "left associative  -> reduce first"},
                           {"-", "/", "/ binds tighter than -"},
                           {"/", "^", "^ binds tighter than /"},
                           {"^", "-", "^ binds tighter than -"},
                           {"(", ")", "matching pair"}};
        for (String[] k : keys)
            System.out.printf("%-3s vs %-3s : %-4s (%s)%n", k[0], k[1], ort.get(k[0]).get(k[1]), k[2]);
    }

    // =====================================================================
    // TASK A4 : Display and verify the ORT
    // =====================================================================
    static void printORT() {
        System.out.println("\n========== OPERATOR RELATION TABLE (ORT) ==========");
        System.out.println("(row = top terminal of stack, column = next input symbol)");
        System.out.printf("%-8s", "");
        for (String b : terminals) System.out.printf("%-8s", b);
        System.out.println();
        for (String a : terminals) {
            System.out.printf("%-8s", a);
            for (String b : terminals) {
                String r = ort.get(a).get(b);
                System.out.printf("%-8s", r.isEmpty() ? "-" : r);
            }
            System.out.println();
        }
    }

    // Hand-derived table, used ONLY to check the program output (never used to build the ORT)
    static final String[] HAND_ORDER = {"num", "-", "/", "^", "(", ")", "$"};
    static final String[][] HAND_ORT = {
        //  num   -    /    ^    (    )    $
        {   "",  ">", ">", ">", "",  ">", ">"   },   // num
        {   "<", ">", "<", "<", "<", ">", ">"   },   // -
        {   "<", ">", ">", "<", "<", ">", ">"   },   // /
        {   "<", ">", ">", "<", "<", ">", ">"   },   // ^
        {   "<", "<", "<", "<", "<", "=", ""    },   // (
        {   "",  ">", ">", ">", "",  ">", ">"   },   // )
        {   "<", "<", "<", "<", "<", "",  "acc" }    // $
    };

    static void compareWithHandTable() {
        System.out.println("\n========== PROGRAM ORT vs HAND-DERIVED ORT ==========");
        int diff = 0;
        for (int i = 0; i < HAND_ORDER.length; i++)
            for (int j = 0; j < HAND_ORDER.length; j++) {
                String prog = ort.get(HAND_ORDER[i]).get(HAND_ORDER[j]);
                if (!prog.equals(HAND_ORT[i][j])) {
                    diff++;
                    System.out.println("DIFFERENT cell [" + HAND_ORDER[i] + ", " + HAND_ORDER[j]
                            + "] program = '" + prog + "', hand = '" + HAND_ORT[i][j] + "'");
                }
            }
        if (diff == 0)
            System.out.println("No differences: all " + (HAND_ORDER.length * HAND_ORDER.length)
                    + " cells of the program ORT match the hand-derived ORT.");

        int lt = 0, gt = 0, eq = 0, blank = 0;
        for (String a : terminals)
            for (String b : terminals) {
                String r = ort.get(a).get(b);
                if (r.equals("<")) lt++; else if (r.equals(">")) gt++;
                else if (r.equals("=")) eq++; else if (r.isEmpty()) blank++;
            }
        System.out.println("Cells: '<' = " + lt + ", '>' = " + gt + ", '=' = " + eq
                + ", blank = " + blank + ", acc = 1");
    }

    static void listBlankCells() {
        System.out.println("\n========== BLANK CELLS (syntax errors) ==========");
        for (String a : terminals)
            for (String b : terminals)
                if (ort.get(a).get(b).isEmpty())
                    System.out.printf("[%-3s, %-3s] : %s%n", a, b, blankReason(a, b));
    }

    static String blankReason(String a, String b) {
        boolean aOpnd = a.equals(operand) || a.equals(")");   // things that END an expression
        boolean bOpnd = b.equals(operand) || b.equals("(");   // things that START an expression
        if (a.equals(operand) && b.equals(operand)) return "two operands with no operator between them (num num)";
        if (a.equals(operand) && b.equals("(")) return "operand followed by '(' - an operator is missing (num ( ...)";
        if (a.equals(")") && b.equals("(")) return "') (' - an operator is missing between the two groups";
        if (a.equals(")") && b.equals(operand)) return "') num' - an operator is missing after ')'";
        if (a.equals("(") && b.equals(END)) return "input ends while a '(' is still open";
        if (a.equals(END) && b.equals(")")) return "')' with no matching '('";
        if (aOpnd && bOpnd) return "two complete operands side by side - operator missing";
        return "these two terminals can never be adjacent in a valid sentential form";
    }

    // =====================================================================
    // TASK A5 : Shift-reduce parser (the relation comes from rel())
    // =====================================================================
    static boolean verbose = true;
    static int lastStep;                                   // step where parsing stopped
    static String lastMessage = "";                        // ACCEPT or the error message
    static List<String[]> reductions = new ArrayList<>();  // {stack before, handle}

    static void row(int step, List<String> stack, List<String> input, String cmp, String action) {
        if (verbose)
            System.out.printf("%-5d%-28s%-28s%-12s%s%n", step, String.join(" ", stack),
                    String.join(" ", input), cmp, action);
    }

    static boolean finish(int step, boolean ok, String msg) {
        lastStep = step;
        lastMessage = msg;
        return ok;
    }

    static boolean parse(String text, boolean useOFT) {
        List<String> tokens = tokenize(text);
        tokens.add(END);
        List<String> stack = new ArrayList<>();
        stack.add(END);
        reductions.clear();
        int ip = 0, step = 0;
        if (verbose) {
            System.out.println("\n========== PARSING TRACE (" + (useOFT ? "OFT" : "ORT") + ") : "
                    + text + " ==========");
            System.out.printf("%-5s%-28s%-28s%-12s%s%n", "Step", "Stack", "Input", "Compare", "Action");
        }
        while (true) {
            step++;
            String a = topTerminal(stack);
            String b = tokens.get(ip);
            List<String> rest = new ArrayList<>(tokens.subList(ip, tokens.size()));
            List<String> before = new ArrayList<>(stack);

            if (!terminals.contains(b)) {
                String m = "ERROR: unknown symbol " + b;
                row(step, before, rest, "-", m);
                return finish(step, false, m);
            }
            if (a.equals(END) && b.equals(END)) {
                boolean ok = stack.size() == 2 && stack.get(1).equals(NT);
                String m = ok ? "ACCEPT" : "ERROR: input ended before a complete expression";
                row(step, before, rest, "$ = $", m);
                return finish(step, ok, m);
            }
            String r = rel(a, b, useOFT);
            String cmp = a + " " + (r.isEmpty() ? "?" : r) + " " + b;
            if (r.isEmpty()) {
                String m = "ERROR: no relation between " + a + " and " + b;
                row(step, before, rest, cmp, m);
                return finish(step, false, m);
            }
            if (b.equals(END) && !r.equals(">")) {            // $ can never be shifted
                String m = "ERROR: unexpected end of input";
                row(step, before, rest, cmp, m);
                return finish(step, false, m);
            }
            if (r.equals("<") || r.equals("=")) {             // SHIFT
                stack.add(b);
                ip++;
                row(step, before, rest, cmp, "Shift " + b);
            } else {                                          // REDUCE: pop the handle
                LinkedList<String> handle = new LinkedList<>();
                if (stack.get(stack.size() - 1).equals(NT)) handle.addFirst(pop(stack));
                String last = pop(stack);
                handle.addFirst(last);
                while (true) {
                    if (stack.get(stack.size() - 1).equals(NT)) handle.addFirst(pop(stack));
                    String t = topTerminal(stack);
                    if (t.equals(END) || rel(t, last, useOFT).equals("<")) break;
                    last = pop(stack);
                    handle.addFirst(last);
                }
                // Handle check: the popped symbols must be exactly a production body
                if (!productions.contains(handle)) {
                    String m = "ERROR: " + handle + " is not a production body";
                    row(step, before, rest, cmp, m);
                    return finish(step, false, m);
                }
                stack.add(NT);
                reductions.add(new String[]{String.join(" ", before), String.join(" ", handle)});
                row(step, before, rest, cmp, "Reduce E -> " + String.join(" ", handle));
            }
        }
    }

    static String pop(List<String> stack) { return stack.remove(stack.size() - 1); }

    static String topTerminal(List<String> stack) {
        for (int i = stack.size() - 1; i >= 0; i--)
            if (!stack.get(i).equals(NT)) return stack.get(i);
        return END;
    }

    // Which operator was reduced first? (read from the reductions recorded in the trace)
    static void reportReductionOrder(String text) {
        for (String[] red : reductions) {
            String[] h = red[1].split(" ");
            if (h.length == 3 && level.containsKey(h[1])) {
                int count = 0;
                for (String s : red[0].split(" ")) if (s.equals(h[1])) count++;
                String which = count > 1 ? "the LAST (rightmost) " : "the FIRST (leftmost) ";
                System.out.println("=> In \"" + text + "\", " + which + h[1] + " is reduced first."
                        + "  First operator reduction: E -> " + red[1] + "  with stack [" + red[0] + "]");
                return;
            }
        }
    }

    static void printResult(String label, boolean ok) {
        System.out.println(label + " : " + (ok ? "ACCEPT" : "REJECT  (" + lastMessage + ", step " + lastStep + ")"));
    }

    static void interactive(boolean withOFT) {
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print("\nEnter an input string, tokens separated by spaces (blank line to quit): ");
            if (!sc.hasNextLine()) break;
            String s = sc.nextLine().trim();
            if (s.isEmpty()) break;
            boolean r1 = parse(s, false);
            int st1 = lastStep; String m1 = lastMessage;
            System.out.println("ORT parser : " + (r1 ? "ACCEPT" : "REJECT  (" + m1 + ", step " + st1 + ")"));
            if (withOFT) {
                boolean r2 = parse(s, true);
                System.out.println("OFT parser : " + (r2 ? "ACCEPT" : "REJECT  (" + lastMessage + ", step " + lastStep + ")"));
            }
        }
    }

    // =====================================================================
    // Relation lookup: ORT mode reads the cell, OFT mode compares f(a) with g(b)
    // =====================================================================
    static String rel(String a, String b, boolean useOFT) {
        if (!useOFT) return ort.get(a).get(b);
        if (a.equals(END) && b.equals(END)) return "acc";      // checked first
        int x = f.get(a), y = g.get(b);
        return x < y ? "<" : (x > y ? ">" : "=");
    }

    // =====================================================================
    // TASK B1 : Build the precedence graph
    // =====================================================================
    static Map<String, Integer> f = new LinkedHashMap<>();
    static Map<String, Integer> g = new LinkedHashMap<>();
    static Map<String, String> parent = new LinkedHashMap<>();        // union-find for "="
    static Map<String, Set<String>> graph = new LinkedHashMap<>();
    static boolean oftExists = false;

    static String find(String x) {
        while (!parent.get(x).equals(x)) x = parent.get(x);
        return x;
    }

    static void union(String x, String y) { parent.put(find(x), find(y)); }

    static void addEdge(String from, String to) {
        graph.computeIfAbsent(find(from), k -> new LinkedHashSet<>()).add(find(to));
    }

    // Display name of a (possibly merged) node, e.g. "f(()=g())"
    static String nodeName(String rep) {
        List<String> members = new ArrayList<>();
        for (String n : parent.keySet()) if (find(n).equals(rep)) members.add(n);
        members.sort((p, q) -> p.charAt(0) - q.charAt(0));    // f(...) before g(...)
        return String.join("=", members);
    }

    static int buildGraph() {
        parent.clear(); graph.clear();
        System.out.println("\n========== PRECEDENCE GRAPH ==========");
        // Step 1: one node f(a) and one node g(a) for every terminal
        for (String a : terminals) {
            parent.put("f(" + a + ")", "f(" + a + ")");
            parent.put("g(" + a + ")", "g(" + a + ")");
        }
        // Step 2: a = b  ->  f(a) and g(b) become one node
        for (String a : terminals)
            for (String b : terminals)
                if (ort.get(a).get(b).equals("=")) {
                    union("f(" + a + ")", "g(" + b + ")");
                    System.out.println("Merged f(" + a + ") and g(" + b + ") into one node  [" + a + " = " + b + "]");
                }
        for (String a : terminals) {
            graph.computeIfAbsent(find("f(" + a + ")"), k -> new LinkedHashSet<>());
            graph.computeIfAbsent(find("g(" + a + ")"), k -> new LinkedHashSet<>());
        }
        // Steps 3 & 4:  a > b : f(a) -> g(b)      a < b : g(b) -> f(a)
        int edges = 0, cells = 0;
        for (String a : terminals)
            for (String b : terminals) {
                String r = ort.get(a).get(b);
                if (r.equals(">")) {
                    addEdge("f(" + a + ")", "g(" + b + ")");
                    System.out.println("f(" + a + ") -> g(" + b + ")   [" + a + " > " + b + "]");
                    edges++; cells++;
                }
                if (r.equals("<")) {
                    addEdge("g(" + b + ")", "f(" + a + ")");
                    System.out.println("g(" + b + ") -> f(" + a + ")   [" + a + " < " + b + "]");
                    edges++; cells++;
                }
            }
        System.out.println("Number of edges: " + edges);
        System.out.println("Number of '<' and '>' cells in the ORT: " + cells
                + (edges == cells ? "  -> equal, OK" : "  -> MISMATCH"));
        System.out.println("Number of nodes after merging: " + graph.size());
        return edges;
    }

    // =====================================================================
    // TASK B2 : Detect cycles (DFS with colours, and remember the cycle)
    // =====================================================================
    static List<String> cyclePath = new ArrayList<>();

    static boolean hasCycle() {
        cyclePath.clear();
        Map<String, Integer> color = new HashMap<>();          // 0 new, 1 on stack, 2 done
        for (String n : graph.keySet())
            if (color.getOrDefault(n, 0) == 0 && dfsCycle(n, color, new ArrayList<>())) return true;
        return false;
    }

    static boolean dfsCycle(String n, Map<String, Integer> color, List<String> path) {
        color.put(n, 1);
        path.add(n);
        for (String m : graph.getOrDefault(n, Collections.emptySet())) {
            if (color.getOrDefault(m, 0) == 1) {                 // back edge -> cycle
                cyclePath = new ArrayList<>(path.subList(path.indexOf(m), path.size()));
                cyclePath.add(m);
                return true;
            }
            if (color.getOrDefault(m, 0) == 0 && dfsCycle(m, color, path)) return true;
        }
        path.remove(path.size() - 1);
        color.put(n, 2);
        return false;
    }

    // returns true if a cycle was found (then no OFT exists)
    static boolean checkCycle() {
        System.out.println("\n========== CYCLE CHECK ==========");
        if (hasCycle()) {
            List<String> names = new ArrayList<>();
            for (String n : cyclePath) names.add(nodeName(n));
            System.out.println("Cycle: " + String.join(" -> ", names));
            System.out.println("The graph has a CYCLE. No operator function table exists.");
            oftExists = false;
            return true;
        }
        System.out.println("The graph has NO cycle, so an operator function table exists.");
        return false;
    }

    // =====================================================================
    // TASK B3 : Compute f and g as longest paths (never typed by hand)
    // =====================================================================
    static Map<String, String> nextOnPath = new HashMap<>();

    static int longest(String n, Map<String, Integer> memo) {
        if (memo.containsKey(n)) return memo.get(n);
        int best = 0;
        String nx = null;
        for (String m : graph.getOrDefault(n, Collections.emptySet())) {
            int len = 1 + longest(m, memo);
            if (len > best) { best = len; nx = m; }
        }
        memo.put(n, best);
        nextOnPath.put(n, nx);
        return best;
    }

    static String pathString(String n) {
        List<String> p = new ArrayList<>();
        for (String cur = n; cur != null; cur = nextOnPath.get(cur)) p.add(nodeName(cur));
        return String.join(" -> ", p);
    }

    static void computeFG() {
        f.clear(); g.clear(); nextOnPath.clear();
        Map<String, Integer> memo = new HashMap<>();
        for (String a : terminals) {
            f.put(a, longest(find("f(" + a + ")"), memo));
            g.put(a, longest(find("g(" + a + ")"), memo));
        }
        System.out.println("\n========== LONGEST PATHS ==========");
        System.out.printf("%-11s%-6s%s%n", "Node", "Len", "Longest path");
        for (String a : terminals)
            System.out.printf("%-11s%-6d%s%n", "f(" + a + ")", f.get(a), pathString(find("f(" + a + ")")));
        for (String a : terminals)
            System.out.printf("%-11s%-6d%s%n", "g(" + a + ")", g.get(a), pathString(find("g(" + a + ")")));
    }

    static void buildOFT() {
        f.clear(); g.clear();
        buildGraph();
        if (checkCycle()) return;          // stop: no OFT
        computeFG();
        oftExists = true;
    }

    // =====================================================================
    // TASK B4 : Display and verify the OFT
    // =====================================================================
    static void printOFT() {
        System.out.println("\n========== OPERATOR FUNCTION TABLE (OFT) ==========");
        System.out.printf("%-8s", "");
        for (String a : terminals) System.out.printf("%-8s", a);
        System.out.printf("%n%-8s", "f");
        for (String a : terminals) System.out.printf("%-8d", f.get(a));
        System.out.printf("%n%-8s", "g");
        for (String a : terminals) System.out.printf("%-8d", g.get(a));
        System.out.println();
    }

    // Hand-derived values (same order as HAND_ORDER), used only for comparison
    static final int[] HAND_F = {6, 2, 4, 4, 0, 6, 0};
    static final int[] HAND_G = {5, 1, 3, 5, 5, 0, 0};

    static void compareWithHandOFT() {
        System.out.println("\n========== PROGRAM OFT vs HAND-DERIVED OFT ==========");
        int diff = 0;
        for (int i = 0; i < HAND_ORDER.length; i++) {
            String a = HAND_ORDER[i];
            if (f.get(a) != HAND_F[i]) { diff++; System.out.println("f(" + a + "): program " + f.get(a) + ", hand " + HAND_F[i]); }
            if (g.get(a) != HAND_G[i]) { diff++; System.out.println("g(" + a + "): program " + g.get(a) + ", hand " + HAND_G[i]); }
        }
        System.out.println(diff == 0 ? "No differences: all 14 values match the hand-derived f and g."
                                     : diff + " value(s) differ.");
    }

    // For every non-blank ORT cell, f(a) vs g(b) must give the same relation
    static boolean verifyOFT() {
        System.out.println("\n========== verifyOFT() ==========");
        int checked = 0, mismatches = 0;
        for (String a : terminals)
            for (String b : terminals) {
                String r = ort.get(a).get(b);
                if (r.isEmpty() || r.equals("acc")) continue;
                checked++;
                int x = f.get(a), y = g.get(b);
                boolean ok = r.equals("<") ? x < y : (r.equals(">") ? x > y : x == y);
                if (!ok) {
                    mismatches++;
                    System.out.println("MISMATCH [" + a + ", " + b + "]: ORT says " + r
                            + " but f(" + a + ")=" + x + ", g(" + b + ")=" + y);
                }
            }
        System.out.println("Checked " + checked + " non-blank cells ( ( = ) needs f(()=g()) ): "
                + mismatches + " mismatch(es).");
        System.out.println(mismatches == 0 ? "The OFT agrees with the ORT on every non-blank cell."
                                           : "The OFT does NOT agree with the ORT.");
        return mismatches == 0;
    }

    // =====================================================================
    // CHALLENGE : unary minus
    // =====================================================================
    // Unary operators are declared with associativity 'P' (prefix).
    static void declareUnary(String op, int lvl) {
        level.put(op, lvl);
        assoc.put(op, 'P');
    }

    // Extra ORT rules for a PREFIX operator u (applied after buildORT()):
    //   theta < u  for every operator theta (incl. u itself): u is always shifted
    //   operand / ')' followed by u : blank (num uminus cannot happen)
    //   u vs binary op b : '>' if u binds tighter than b, else '<'
    static void applyUnaryRules() {
        for (String u : level.keySet()) {
            if (assoc.get(u) != 'P') continue;
            for (String a : level.keySet()) setRel(a, u, "<");
            setRel(operand, u, "");
            if (hasParens) setRel(")", u, "");
            for (String b : level.keySet())
                if (assoc.get(b) != 'P') setRel(u, b, level.get(u) > level.get(b) ? ">" : "<");
        }
    }

    // Lexer: '-' becomes uminus at the start, after another operator, or after '('
    static List<String> tokenize(String input) {
        List<String> raw = new ArrayList<>();
        input = input.trim();
        if (!input.isEmpty()) raw.addAll(Arrays.asList(input.split("\\s+")));
        if (!level.containsKey("uminus")) return raw;
        List<String> out = new ArrayList<>();
        for (String t : raw) {
            if (t.equals("-")) {
                String prev = out.isEmpty() ? null : out.get(out.size() - 1);
                if (prev == null || level.containsKey(prev) || prev.equals("(")) t = "uminus";
            }
            out.add(t);
        }
        if (verbose && !out.equals(raw)) System.out.println("\nTokens after lexer: " + String.join(" ", out));
        return out;
    }

    static void runGrammar(String[] tests) {
        printGrammar();
        identifyTerminals();
        if (!checkOperatorGrammar()) return;
        buildORT();
        applyUnaryRules();
        printORT();
        buildOFT();
        if (oftExists) { printOFT(); verifyOFT(); }

        List<String> summary = new ArrayList<>();
        for (String s : tests) {
            boolean a = parse(s, false);
            String ra = a ? "ACCEPT" : "REJECT (step " + lastStep + ")";
            String rb = "-";
            if (oftExists) {
                boolean b = parse(s, true);
                rb = b ? "ACCEPT" : "REJECT (step " + lastStep + ")";
            }
            summary.add(String.format("%-24s ORT: %-18s OFT: %s", s, ra, rb));
        }
        System.out.println("\n========== SUMMARY ==========");
        for (String line : summary) System.out.println(line);
    }

    // Second (optional) challenge: operators entered at run time
    static void runCustom() {
        Scanner sc = new Scanner(System.in);
        System.out.print("Operand token (e.g. num): ");
        String opd = sc.nextLine().trim();
        System.out.print("Number of binary operators: ");
        int n = Integer.parseInt(sc.nextLine().trim());
        for (int i = 1; i <= n; i++) {
            System.out.print("Operator " + i + " as <symbol> <level> <L|R>: ");
            String[] p = sc.nextLine().trim().split("\\s+");
            addProduction(NT, p[0], NT);
            declareOperator(p[0], Integer.parseInt(p[1]), Character.toUpperCase(p[2].charAt(0)));
        }
        System.out.print("Allow parentheses ( E )? (y/n): ");
        if (sc.nextLine().trim().toLowerCase().startsWith("y")) addProduction("(", NT, ")");
        System.out.print("Add unary minus (E -> uminus E)? (y/n): ");
        if (sc.nextLine().trim().toLowerCase().startsWith("y")) {
            System.out.print("Level for uminus: ");
            int lv = Integer.parseInt(sc.nextLine().trim());
            addProduction("uminus", NT);
            declareUnary("uminus", lv);
        }
        addProduction(opd);
        runGrammar(new String[0]);
        if (!oftExists && ort.isEmpty()) return;
        while (true) {
            System.out.print("\nEnter an input string (blank line to quit): ");
            if (!sc.hasNextLine()) break;
            String s = sc.nextLine().trim();
            if (s.isEmpty()) break;
            boolean a = parse(s, false);
            System.out.println("ORT parser : " + (a ? "ACCEPT" : "REJECT (" + lastMessage + ")"));
            if (oftExists) {
                boolean b = parse(s, true);
                System.out.println("OFT parser : " + (b ? "ACCEPT" : "REJECT (" + lastMessage + ")"));
            }
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--custom")) {   // java Challenge --custom
            runCustom();
            return;
        }
        System.out.println("################ CHALLENGE : UNARY MINUS ################");
        createGrammar();                     // E -> E - E | E / E | E ^ E | ( E ) | num
        addProduction("uminus", "E");       // E -> uminus E
        level.clear(); assoc.clear();
        declareOperator("-", 1, 'L');
        declareOperator("/", 2, 'L');
        declareUnary("uminus", 3);          // above - and /, below ^
        declareOperator("^", 4, 'R');

        System.out.println("Precedence choice for uminus: level 3 (above - and /, below ^).");
        System.out.println("Justification: in mathematics -x^2 means -(x^2), so  - num ^ num  should be");
        System.out.println("-(num ^ num): ^ must be reduced before uminus. Putting uminus above - and /");
        System.out.println("makes  - num - num  mean (-num) - num  and  - num / num  mean (-num) / num.\n");

        String[] tests = {"- num - num", "num - - num", "( - num ) ^ num", "- num ^ num",
                          "num - num / num", "num ^ - num", "- - num", "num -"};
        runGrammar(tests);

        System.out.println();
        verbose = false;
        parse("- num ^ num", false);
        System.out.println("Reductions for - num ^ num (in order):");
        for (String[] r : reductions) System.out.println("   E -> " + r[1] + "      (stack before: " + r[0] + ")");
        System.out.println("=> ^ is reduced before uminus, so - num ^ num = -(num ^ num).");
        verbose = true;
    }
}