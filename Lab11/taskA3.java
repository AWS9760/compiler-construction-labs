import java.util.*;

public class taskA3 {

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

    // Hand-derived canonical collection of LR(1) items (written with '.' for the dot)
    static final String[][] HAND_COLLECTION = {
        {"S' -> . S , $", "S -> . L = R , $", "S -> . R , $", "L -> . * R , =|$", "L -> . id , =|$", "R -> . L , $"}, // I0
        {"S' -> S . , $"},                                                                    // I1
        {"S -> L . = R , $", "R -> L . , $"},                                                 // I2
        {"S -> R . , $"},                                                                     // I3
        {"L -> * . R , =|$", "R -> . L , =|$", "L -> . * R , =|$", "L -> . id , =|$"},        // I4
        {"L -> id . , =|$"},                                                                  // I5
        {"S -> L = . R , $", "R -> . L , $", "L -> . * R , $", "L -> . id , $"},              // I6
        {"R -> L . , =|$"},                                                                   // I7
        {"L -> * R . , =|$"},                                                                 // I8
        {"R -> L . , $"},                                                                     // I9
        {"S -> L = R . , $"},                                                                 // I10
        {"L -> * . R , $", "R -> . L , $", "L -> . * R , $", "L -> . id , $"},                // I11
        {"L -> id . , $"},                                                                    // I12
        {"L -> * R . , $"},                                                                   // I13
    };
    static final String[] HAND_TRANSITIONS = {
        "0 S 1", "0 L 2", "0 R 3", "0 * 4", "0 id 5", "2 = 6", "4 L 7", "4 R 8", "4 * 4", "4 id 5",
        "6 L 9", "6 R 10", "6 * 11", "6 id 12", "11 L 9", "11 R 13", "11 * 11", "11 id 12"};

    // closure of I0 again, printing how the lookahead of every new item is found
    static void explainI0() {
        System.out.println("\n========== LOOKAHEADS OF I0 FROM FIRST(beta a) ==========");
        Set<Item> result = new LinkedHashSet<>();
        result.add(new Item(0, 0, END));
        System.out.println("[" + itemText(0, 0) + ", $]   the augmented item always has the lookahead $");
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Item it : new ArrayList<>(result)) {
                String b = symbolAfterDot(it);
                if (b == null || !nonTerminals.contains(b)) continue;
                List<String> body = rhs.get(it.prod());
                List<String> beta = body.subList(it.dot() + 1, body.size());
                Set<String> las = firstOfString(beta, it.look());
                List<String> added = new ArrayList<>();
                for (int p = 0; p < lhs.size(); p++)
                    if (lhs.get(p).equals(b))
                        for (String la : las)
                            if (result.add(new Item(p, 0, la))) { changed = true; added.add("[" + itemText(p, 0) + ", " + la + "]"); }
                if (!added.isEmpty())
                    System.out.println("from [" + itemText(it.prod(), it.dot()) + ", " + it.look() + "]: dot before " + b
                            + ", beta = " + (beta.isEmpty() ? EPS : String.join(" ", beta)) + ", a = " + it.look()
                            + ", FIRST(beta a) = " + las + "\n      adds " + String.join("  ", added));
            }
        }
        System.out.println("\nSummary for I0:");
        for (Map.Entry<String, String> e : lookaheadsByCore(result).entrySet())
            System.out.println("    " + e.getKey() + " , " + e.getValue());
        System.out.println("L -> " + DOT + " * R gets =|$ because it is added twice: from [S -> " + DOT + " L = R, $] (beta = \"= R\","
                + " FIRST(= R $) = {=}) and from [R -> " + DOT + " L, $] (beta empty, FIRST($) = {$}).");
        System.out.println("R -> " + DOT + " L gets only $ because its only source is [S -> " + DOT + " R, $], where beta is empty"
                + " and the lookahead $ is copied.");
    }

    static void compareWithHand() {
        System.out.println("\n========== PROGRAM COLLECTION vs HAND-DERIVED COLLECTION ==========");
        int diff = 0;
        boolean[] seen = new boolean[clrStates.size()];
        for (int h = 0; h < HAND_COLLECTION.length; h++) {
            Set<String> hk = handKeys(HAND_COLLECTION[h]);
            int p = -1;
            for (int i = 0; i < clrStates.size(); i++) if (itemKeys(clrStates.get(i)).equals(hk)) p = i;
            if (p < 0) { diff++; System.out.println("Hand I" + h + " is not produced by the program (an item or lookahead was mis-derived by hand)"); }
            else {
                seen[p] = true;
                if (p != h) { diff++; System.out.println("Hand I" + h + " = program I" + p + " (same items, numbered differently)"); }
            }
        }
        for (int i = 0; i < clrStates.size(); i++) if (!seen[i]) { diff++; System.out.println("Program I" + i + " is missing from the hand collection"); }
        Set<String> prog = new TreeSet<>();
        for (int i = 0; i < clrTrans.size(); i++)
            for (Map.Entry<String, Integer> e : clrTrans.get(i).entrySet()) prog.add(i + " " + e.getKey() + " " + e.getValue());
        Set<String> hand = new TreeSet<>(Arrays.asList(HAND_TRANSITIONS));
        if (!prog.equals(hand)) { diff++; System.out.println("Transitions differ: program " + prog + "  hand " + hand); }
        System.out.println(diff == 0 ? "No differences: all " + clrStates.size() + " states (items, lookaheads and numbering) and all "
                + prog.size() + " transitions match the hand-derived collection." : diff + " difference(s).");
    }

    static void sameCorePairs() {
        System.out.println("\n========== STATES WITH THE SAME CORE ==========");
        Map<Set<String>, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < clrStates.size(); i++) {
            Set<String> core = new TreeSet<>();
            for (Item it : clrStates.get(i)) core.add(it.prod() + "." + it.dot());
            groups.computeIfAbsent(core, k -> new ArrayList<>()).add(i);
        }
        int pairs = 0;
        for (List<Integer> g : groups.values())
            if (g.size() > 1) {
                pairs++;
                StringBuilder sb = new StringBuilder();
                for (int i : g) sb.append("I").append(i).append(" ").append(lookaheadsByCore(clrStates.get(i)).values()).append("   ");
                System.out.println("Same core: " + sb);
            }
        System.out.println(pairs + " groups of states with the same core (they differ only in the lookaheads).");
    }

    public static void main(String[] args) {
        System.out.println("################ TASK A3 : CANONICAL COLLECTION OF LR(1) ITEMS ################");
        createGrammar();
        augment();
        identifySymbols();
        computeFirstFollow();
        printGrammar();
        printFirst();
        buildCollection();
        printCollection("CANONICAL COLLECTION OF LR(1) ITEMS", clrStates, clrTrans, null);
        compareWithHand();
        explainI0();
        sameCorePairs();
    }
}