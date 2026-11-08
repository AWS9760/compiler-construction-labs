import java.util.*;

public class taskA1 {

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

    public static void main(String[] args) {
        System.out.println("################ TASK A1 : STORE THE GRAMMAR ################");
        createGrammar();
        printGrammar();
        System.out.println("\nStored production bodies (E -> ...):");
        for (List<String> body : productions) System.out.println("  " + body);
    }
}