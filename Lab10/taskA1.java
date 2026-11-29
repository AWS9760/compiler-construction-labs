import java.util.*;


public class taskA1 {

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

    public static void main(String[] args) {
        System.out.println("################ TASK A1 : STORE AND AUGMENT GRAMMAR G1 ################");
        createGrammarG1();
        System.out.println("Productions entered with addProduction() (before augmentation):");
        for (Production p : productions) System.out.println("   " + p.no + ".  " + p);

        augmentAndIdentifySymbols();          // adds S' -> S as production 0, finds terminals, adds $
        System.out.println();
        printGrammar();

        System.out.println("\nProduction 0 (" + productions.get(0) + ") was added automatically.");
        System.out.println("Number of productions (including 0): " + productions.size());
        System.out.println("Number of non-terminals: " + nonTerminals.size()
                + "   Number of terminals (including $): " + terminals.size());
        System.out.println("No items, states or table entries are hard-coded: they are all built from this grammar.");
    }
}