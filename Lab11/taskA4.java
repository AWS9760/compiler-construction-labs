import java.util.*;

public class taskA4 {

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

    // Hand-derived CLR(1) table, columns = * id $  (used only for the comparison)
    static final String[][] HAND_ACTION = {
        {"",   "S4",  "S5",  ""},     // 0
        {"",   "",    "",    "acc"},  // 1
        {"S6", "",    "",    "R5"},   // 2
        {"",   "",    "",    "R2"},   // 3
        {"",   "S4",  "S5",  ""},     // 4
        {"R4", "",    "",    "R4"},   // 5
        {"",   "S11", "S12", ""},     // 6
        {"R5", "",    "",    "R5"},   // 7
        {"R3", "",    "",    "R3"},   // 8
        {"",   "",    "",    "R5"},   // 9
        {"",   "",    "",    "R1"},   // 10
        {"",   "S11", "S12", ""},     // 11
        {"",   "",    "",    "R4"},   // 12
        {"",   "",    "",    "R3"},   // 13
    };
    static final String[] HAND_GOTO = {"0 S 1", "0 L 2", "0 R 3", "4 L 7", "4 R 8", "6 L 9", "6 R 10", "11 L 9", "11 R 13"};
    static final String[] COLS = {"=", "*", "id", "$"};

    static void compareWithHand() {
        System.out.println("\n========== PROGRAM TABLE vs HAND-DERIVED TABLE ==========");
        int diff = 0;
        for (int i = 0; i < HAND_ACTION.length; i++)
            for (int j = 0; j < COLS.length; j++)
                if (!cell(i, COLS[j]).equals(HAND_ACTION[i][j])) {
                    diff++;
                    System.out.println("ACTION[" + i + ", " + COLS[j] + "]: program '" + cell(i, COLS[j]) + "', hand '" + HAND_ACTION[i][j] + "'");
                }
        Set<String> prog = new TreeSet<>();
        for (int i = 0; i < gotoTable.size(); i++)
            for (Map.Entry<String, Integer> e : gotoTable.get(i).entrySet()) prog.add(i + " " + e.getKey() + " " + e.getValue());
        if (!prog.equals(new TreeSet<>(Arrays.asList(HAND_GOTO)))) { diff++; System.out.println("GOTO part differs: " + prog); }
        System.out.println(diff == 0 ? "No differences: all " + (HAND_ACTION.length * COLS.length) + " ACTION cells and all "
                + prog.size() + " GOTO entries match the hand-derived table." : diff + " difference(s).");
    }

    static void studyState2() {
        int s = -1;
        for (int i = 0; i < clrStates.size(); i++)
            for (Item it : clrStates.get(i))
                if (it.prod() == 1 && it.dot() == 1) s = i;          // the state with S -> L . = R
        System.out.println("\n========== STUDY OF STATE " + s + " ==========");
        for (Map.Entry<String, String> e : lookaheadsByCore(clrStates.get(s)).entrySet())
            System.out.println("    " + e.getKey() + " , " + e.getValue());
        for (String t : terminals)
            System.out.println("  ACTION[" + s + ", " + t + "] = " + (cell(s, t).isEmpty() ? "blank (error)" : cell(s, t)));
        System.out.println("FOLLOW(R) = " + follow.get("R") + " contains '=', but the CLR(1) table does not use FOLLOW.");
        System.out.println("The completed item in this state is [R -> L " + DOT + ", $]: its lookahead is only $, so R5 goes only");
        System.out.println("under $. The '=' column receives only S" + clrTrans.get(s).get("=") + " from [S -> L " + DOT
                + " = R, $]. One entry per cell, so there is no conflict.");
        System.out.println("The lookahead is $ because this L was reached from I0, where R -> " + DOT + " L came from [S -> " + DOT
                + " R, $]: an R at the start of a statement is the whole statement and only $ can follow it.");
    }

    public static void main(String[] args) {
        System.out.println("################ TASK A4 : CLR(1) TABLE ################");
        createGrammar();
        augment();
        identifySymbols();
        computeFirstFollow();
        printGrammar();
        buildCollection();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        buildTable(clrStates, clrTrans, "CLR");
        printTable("CLR(1) PARSING TABLE", clrStates.size());
        System.out.println(conflictLog.isEmpty() ? "=> The grammar IS CLR(1)." : "=> The grammar is NOT CLR(1).");
        compareWithHand();
        studyState2();
    }
}