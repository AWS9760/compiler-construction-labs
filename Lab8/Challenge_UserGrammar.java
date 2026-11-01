package Lab8;

import java.util.*;

public class Challenge_UserGrammar {

    static final String EPSILON = "ε";   // ε
    static final String END = "$";

    static Map<String, List<List<String>>> grammar = new LinkedHashMap<>();
    static Set<String> nonTerminals = new LinkedHashSet<>();
    static Set<String> terminals = new LinkedHashSet<>();
    static String startSymbol;
    static Map<String, Set<String>> first = new LinkedHashMap<>();
    static Map<String, Set<String>> follow = new LinkedHashMap<>();
    static Map<String, Map<String, List<String>>> table = new LinkedHashMap<>();

    public static void main(String[] args) {
        useUtf8Output();
        Scanner sc = new Scanner(System.in);

        List<String> rules = readGrammar(sc);              // Read + Validate Grammar
        if (rules == null) return;

        storeGrammar(rules.toArray(new String[0]));
        identifySymbols();                                 // Find Terminals
        startSymbol = declared.get(0);                     // first non-terminal entered
        calculateFirstSets();                              // Calculate FIRST
        calculateFollowSets();                             // Calculate FOLLOW

        System.out.println();
        printGrammar();
        printSymbols();
        printFirstSets();
        printFollowSets();

        if (!checkLL1()) {                                 // Check LL(1)
            System.out.println("Parsing stopped: a non-LL(1) grammar cannot be parsed predictively.");
            return;
        }
        buildParsingTable();                               // Build Parsing Table
        printParsingTable();

        while (true) {                                     // Parse Input
            System.out.print("\nEnter input string to parse (empty line or 'exit' to quit): ");
            String input = nextLine(sc);
            if (input == null || input.trim().isEmpty() || input.trim().equalsIgnoreCase("exit")) break;
            parse(input);
        }
        System.out.println("Done.");
    }

    /** Print ε, ∩, ∅ correctly (on Windows cmd also run: chcp 65001) */
    static void useUtf8Output() {
        System.setOut(new java.io.PrintStream(
                new java.io.FileOutputStream(java.io.FileDescriptor.out), true,
                java.nio.charset.StandardCharsets.UTF_8));
    }

    // ============== Challenge: read and validate the user's grammar ==============
    static List<String> declared = new ArrayList<>();     // non-terminals in the order entered

    /** Reads the grammar. Returns the validated rules, or null if the input is invalid. */
    static List<String> readGrammar(Scanner sc) {
        System.out.print("Enter number of non-terminals: ");
        int n;
        try {
            n = Integer.parseInt(nextLine(sc).trim());
        } catch (NumberFormatException e) {
            System.out.println("ERROR: the number of non-terminals must be a whole number.");
            return null;
        }
        if (n <= 0) { System.out.println("ERROR: there must be at least one non-terminal."); return null; }

        System.out.println("Enter non-terminals (separated by spaces):");
        String[] names = nextLine(sc).trim().split("\\s+");
        if (names.length != n || names[0].isEmpty()) {
            System.out.println("ERROR: expected " + n + " non-terminals but got "
                    + (names[0].isEmpty() ? 0 : names.length) + ".");
            return null;
        }
        for (String nm : names) {
            if (nm.equals(END) || isEpsilon(nm) || nm.contains("->") || nm.contains("|")) {
                System.out.println("ERROR: '" + nm + "' cannot be used as a non-terminal name.");
                return null;
            }
            if (declared.contains(nm)) { System.out.println("ERROR: non-terminal '" + nm + "' declared twice."); return null; }
            declared.add(nm);
        }

        System.out.println("Enter productions, one non-terminal per line, symbols separated by spaces");
        System.out.println("(use ε, eps or # for epsilon; press Enter on an empty line to finish):");
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = nextLine(sc)) != null && !line.trim().isEmpty()) lines.add(line.trim());

        return validateGrammar(lines) ? lines : null;
    }

    static String nextLine(Scanner sc) { return sc.hasNextLine() ? sc.nextLine() : null; }

    /** Checks the productions before anything is calculated. */
    static boolean validateGrammar(List<String> lines) {
        System.out.println("\n========== GRAMMAR VALIDATION ==========");
        boolean ok = true;
        if (lines.isEmpty()) { System.out.println("ERROR: no productions entered."); return false; }

        Map<String, List<List<String>>> seen = new LinkedHashMap<>();
        for (String l : lines) {
            String[] sides = l.split("->", -1);
            if (sides.length != 2) {
                System.out.println("ERROR: '" + l + "' must contain exactly one '->'.");
                ok = false;
                continue;
            }
            String lhs = sides[0].trim();
            if (!declared.contains(lhs)) {
                System.out.println("ERROR: '" + lhs + "' on the left of '" + l + "' is not a declared non-terminal.");
                ok = false;
                continue;
            }
            for (String alt : sides[1].split("\\|", -1)) {
                String a = alt.trim();
                if (a.isEmpty()) {
                    System.out.println("ERROR: empty alternative in '" + l + "' (write ε for epsilon).");
                    ok = false;
                    continue;
                }
                List<String> syms = Arrays.asList(a.split("\\s+"));
                for (String s : syms) {
                    if (s.equals(END)) {
                        System.out.println("ERROR: '$' is reserved for end of input and cannot appear in '" + l + "'.");
                        ok = false;
                    }
                    if (isEpsilon(s) && syms.size() > 1) {
                        System.out.println("ERROR: ε must appear alone in an alternative: '" + a + "'.");
                        ok = false;
                    }
                    if (!declared.contains(s) && !isEpsilon(s))
                        for (String nt : declared)
                            if (s.length() > nt.length() && s.contains(nt) && !Character.isLetterOrDigit(s.charAt(0))) {
                                System.out.println("WARNING: terminal '" + s + "' contains non-terminal '" + nt
                                        + "' - did you forget spaces between symbols?");
                                break;
                            }
                }
                List<List<String>> alts = seen.computeIfAbsent(lhs, k -> new ArrayList<>());
                if (alts.contains(syms)) System.out.println("WARNING: duplicate production " + lhs + " -> " + a + " (ignored)");
                alts.add(syms);
                if (syms.get(0).equals(lhs))
                    System.out.println("WARNING: " + lhs + " -> " + a + " is left-recursive; "
                            + "an LL(1) parser cannot use it (expect a conflict).");
            }
        }
        for (String nt : declared)
            if (!seen.containsKey(nt)) {
                System.out.println("ERROR: non-terminal '" + nt + "' has no production.");
                ok = false;
            }
        if (ok) {                                          // reachability from the start symbol
            Set<String> reach = new LinkedHashSet<>(List.of(declared.get(0)));
            Deque<String> work = new ArrayDeque<>(reach);
            while (!work.isEmpty())
                for (List<String> alt : seen.get(work.pop()))
                    for (String s : alt)
                        if (declared.contains(s) && reach.add(s)) work.push(s);
            for (String nt : declared)
                if (!reach.contains(nt))
                    System.out.println("WARNING: non-terminal '" + nt + "' is unreachable from " + declared.get(0) + ".");
        }
        System.out.println(ok ? "Grammar is valid." : "Grammar is invalid - fix the errors above and run again.");
        return ok;
    }

    // ======================= Task 1: Store the grammar =======================
    /** Each rule "A -> x y | z" becomes grammar[A] = [[x, y], [z]] */
    static void storeGrammar(String[] rules) {
        for (String rule : rules) {
            String[] sides = rule.split("->");
            String lhs = sides[0].trim();
            for (String alternative : sides[1].split("\\|")) {
                List<String> rhs = new ArrayList<>(Arrays.asList(alternative.trim().split("\\s+")));
                if (rhs.size() == 1 && isEpsilon(rhs.get(0))) rhs = new ArrayList<>(List.of(EPSILON));
                List<List<String>> alts = grammar.computeIfAbsent(lhs, k -> new ArrayList<>());
                if (!alts.contains(rhs)) alts.add(rhs);         // ignore duplicate alternatives
            }
        }
    }

    static boolean isEpsilon(String s) {
        return s.equals(EPSILON) || s.equalsIgnoreCase("eps") || s.equalsIgnoreCase("epsilon") || s.equals("#");
    }

    static void printGrammar() {
        System.out.println("========== GRAMMAR ==========");
        for (String nt : grammar.keySet()) {
            List<String> alts = new ArrayList<>();
            for (List<String> p : grammar.get(nt)) alts.add(rhs(p));
            System.out.println(nt + " -> " + String.join(" | ", alts));
        }
    }

    // ===================== Task 2: Identify the symbols ======================
    static void identifySymbols() {
        nonTerminals.addAll(grammar.keySet());                 // every left-hand side
        startSymbol = grammar.keySet().iterator().next();      // LHS of the first rule
        for (List<List<String>> productions : grammar.values())
            for (List<String> production : productions)
                for (String symbol : production)               // anything else on a RHS
                    if (!nonTerminals.contains(symbol) && !symbol.equals(EPSILON))
                        terminals.add(symbol);
        terminals.add(END);
    }

    static void printSymbols() {
        System.out.println("\n========== SYMBOLS ==========");
        System.out.println("Non-terminals : " + fmt(nonTerminals));
        Set<String> t = new LinkedHashSet<>(terminals);
        t.remove(END);
        System.out.println("Terminals     : " + fmt(t) + "   (plus end marker $)");
        System.out.println("Start symbol  : " + startSymbol);
    }

    // ========================== Task 3: FIRST sets ===========================
    static void calculateFirstSets() {
        for (String nt : nonTerminals) first.put(nt, new LinkedHashSet<>());
        boolean changed;
        do {                                    // repeat until no FIRST set grows
            changed = false;
            for (String nt : nonTerminals)
                for (List<String> production : grammar.get(nt))
                    if (first.get(nt).addAll(firstOfSequence(production))) changed = true;
        } while (changed);
    }

    /** FIRST of a string of grammar symbols X1 X2 ... Xn */
    static Set<String> firstOfSequence(List<String> sequence) {
        Set<String> result = new LinkedHashSet<>();
        boolean allNullable = true;
        for (String symbol : sequence) {
            if (symbol.equals(EPSILON)) break;                  // ε contributes nothing
            if (!nonTerminals.contains(symbol)) {               // terminal: stop here
                result.add(symbol);
                allNullable = false;
                break;
            }
            Set<String> symbolFirst = first.get(symbol);
            for (String s : symbolFirst) if (!s.equals(EPSILON)) result.add(s);
            if (!symbolFirst.contains(EPSILON)) { allNullable = false; break; }
        }
        if (allNullable) result.add(EPSILON);                   // every symbol can vanish
        return result;
    }

    static void printFirstSets() {
        System.out.println("\n========== FIRST SETS ==========");
        for (String nt : nonTerminals) System.out.println("FIRST(" + nt + ") = " + fmt(first.get(nt)));
    }

    // ========================== Task 4: FOLLOW sets ==========================
    static void calculateFollowSets() {
        for (String nt : nonTerminals) follow.put(nt, new LinkedHashSet<>());
        follow.get(startSymbol).add(END);                       // rule 1: $ in FOLLOW(start)
        boolean changed;
        do {
            changed = false;
            for (String lhs : nonTerminals)
                for (List<String> production : grammar.get(lhs))
                    for (int i = 0; i < production.size(); i++) {
                        String B = production.get(i);
                        if (!nonTerminals.contains(B)) continue;
                        List<String> beta = production.subList(i + 1, production.size());
                        Set<String> firstBeta = firstOfSequence(beta);
                        // rule 2: A -> α B β  =>  FIRST(β) - {ε} is added to FOLLOW(B)
                        for (String s : firstBeta)
                            if (!s.equals(EPSILON) && follow.get(B).add(s)) changed = true;
                        // rule 3: β is empty or can derive ε  =>  FOLLOW(A) is added to FOLLOW(B)
                        if (firstBeta.contains(EPSILON))
                            if (follow.get(B).addAll(follow.get(lhs))) changed = true;
                    }
        } while (changed);
    }

    static void printFollowSets() {
        System.out.println("\n========== FOLLOW SETS ==========");
        for (String nt : nonTerminals) System.out.println("FOLLOW(" + nt + ") = " + fmt(follow.get(nt)));
    }

    // ======================= Task 5: LL(1) grammar check =====================
    static boolean checkLL1() {
        System.out.println("\n========== LL(1) CHECK ==========");
        boolean isLL1 = true;
        for (String nt : nonTerminals) {
            List<List<String>> prods = grammar.get(nt);
            if (prods.size() < 2) {
                System.out.println(nt + " : only one production, no conflict possible");
                continue;
            }
            System.out.println(nt + " : " + prods.size() + " productions");
            for (List<String> p : prods)
                System.out.println("    FIRST(" + rhs(p) + ") = " + fmt(firstOfSequence(p)));

            for (int i = 0; i < prods.size(); i++)
                for (int j = i + 1; j < prods.size(); j++) {
                    List<String> p1 = prods.get(i), p2 = prods.get(j);
                    Set<String> f1 = firstOfSequence(p1), f2 = firstOfSequence(p2);

                    // FIRST/FIRST: both alternatives can start with the same terminal
                    // (or both can derive ε)
                    Set<String> ff = intersect(f1, f2);
                    System.out.println("    FIRST(" + rhs(p1) + ") ∩ FIRST(" + rhs(p2) + ") = " + fmt(ff));
                    if (!ff.isEmpty()) {
                        reportConflict("FIRST/FIRST", nt, p1, p2, ff);
                        isLL1 = false;
                    }

                    // FIRST/FOLLOW: one alternative derives ε and the other starts
                    // with a terminal that can also follow nt
                    if (f1.contains(EPSILON) && checkFirstFollow(nt, p2, p1)) isLL1 = false;
                    if (f2.contains(EPSILON) && checkFirstFollow(nt, p1, p2)) isLL1 = false;
                }
        }
        System.out.println(isLL1 ? "\nGrammar is LL(1)" : "\nGrammar is NOT LL(1)");
        return isLL1;
    }

    /** nullable = the alternative that derives ε; other = the alternative compared with FOLLOW */
    static boolean checkFirstFollow(String nt, List<String> other, List<String> nullable) {
        Set<String> fo = new LinkedHashSet<>(firstOfSequence(other));
        fo.remove(EPSILON);
        Set<String> c = intersect(fo, follow.get(nt));
        System.out.println("    " + EPSILON + " ∈ FIRST(" + rhs(nullable) + ")  =>  FIRST(" + rhs(other)
                + ") ∩ FOLLOW(" + nt + ") = " + fmt(fo) + " ∩ " + fmt(follow.get(nt)) + " = " + fmt(c));
        if (c.isEmpty()) return false;
        reportConflict("FIRST/FOLLOW", nt, other, nullable, c);
        return true;
    }

    static void reportConflict(String type, String nt, List<String> p1, List<String> p2, Set<String> symbols) {
        System.out.println("    *** " + type + " CONFLICT ***");
        System.out.println("        Non-terminal            : " + nt);
        System.out.println("        Conflicting productions : " + prod(nt, p1) + "   and   " + prod(nt, p2));
        System.out.println("        Conflict type           : " + type);
        System.out.println("        Conflicting terminal(s) : " + fmt(symbols));
    }

    static Set<String> intersect(Set<String> a, Set<String> b) {
        Set<String> r = new LinkedHashSet<>(a);
        r.retainAll(b);
        return r;
    }

    // ========================= Task 6: Parsing table =========================
    static void buildParsingTable() {
        for (String nt : nonTerminals) {
            table.put(nt, new LinkedHashMap<>());
            for (List<String> production : grammar.get(nt)) {
                Set<String> fp = firstOfSequence(production);
                // rule 1: for each terminal a in FIRST(α), M[A, a] = A -> α
                for (String a : fp)
                    if (!a.equals(EPSILON)) addEntry(nt, a, production);
                // rule 2: if ε in FIRST(α), for each b in FOLLOW(A), M[A, b] = A -> α
                if (fp.contains(EPSILON))
                    for (String b : follow.get(nt)) addEntry(nt, b, production);
            }
        }
    }

    static void addEntry(String nt, String t, List<String> production) {
        List<String> old = table.get(nt).get(t);
        if (old != null && !old.equals(production))
            System.out.println("WARNING: multiple entries in M[" + nt + ", " + t + "]");
        table.get(nt).put(t, production);
    }

    static void printParsingTable() {
        System.out.println("\n========== LL(1) PARSING TABLE ==========");
        List<String> cols = new ArrayList<>(terminals);
        int w = "Non-Terminal".length();
        for (String c : cols) w = Math.max(w, c.length());
        for (String nt : nonTerminals)
            for (List<String> p : table.get(nt).values()) w = Math.max(w, prod(nt, p).length());
        w += 2;

        StringBuilder line = new StringBuilder();
        for (int i = 0; i <= cols.size(); i++) line.append("+").append("-".repeat(w));
        line.append("+");

        System.out.println(line);
        StringBuilder header = new StringBuilder("|" + pad("Non-Terminal", w));
        for (String c : cols) header.append("|").append(pad(c, w));
        System.out.println(header.append("|"));
        System.out.println(line);
        for (String nt : nonTerminals) {
            StringBuilder row = new StringBuilder("|" + pad(nt, w));
            for (String c : cols) {
                List<String> p = table.get(nt).get(c);
                row.append("|").append(pad(p == null ? "" : prod(nt, p), w));
            }
            System.out.println(row.append("|"));
        }
        System.out.println(line);
        System.out.println("(empty cell = syntax error)");

        System.out.println("\nTable entries:");
        for (String nt : nonTerminals)
            for (String c : cols) {
                List<String> p = table.get(nt).get(c);
                if (p != null) System.out.println("M[" + nt + ", " + c + "] = " + prod(nt, p));
            }
    }

    static String pad(String s, int w) {
        int left = (w - s.length()) / 2;
        return " ".repeat(left) + s + " ".repeat(w - s.length() - left);
    }

    // ======================= Task 7: Predictive parser =======================
    static boolean parse(String input) {
        List<String> tokens = tokenize(input);
        tokens.add(END);

        List<String> stack = new ArrayList<>();      // index 0 = bottom of stack
        stack.add(END);
        stack.add(startSymbol);
        int ip = 0;                                  // input pointer

        System.out.println("\n========== PARSING TRACE ==========");
        System.out.println("Input string: " + input);
        List<String[]> rows = new ArrayList<>();
        boolean accepted = false;

        while (true) {
            String top = stack.get(stack.size() - 1);
            String a = tokens.get(ip);               // lookahead
            String stackText = String.join(" ", stack);
            String inputText = String.join(" ", tokens.subList(ip, tokens.size()));
            String action;
            boolean stop = false;

            if (top.equals(END) && a.equals(END)) {
                action = "ACCEPT";
                accepted = true;
                stop = true;
            } else if (!terminals.contains(a)) {
                action = "ERROR: unknown symbol '" + a + "'";
                stop = true;
            } else if (top.equals(END)) {
                action = "ERROR: extra input '" + a + "' after a complete expression";
                stop = true;
            } else if (!nonTerminals.contains(top)) {          // terminal on top: must match
                if (top.equals(a)) {
                    stack.remove(stack.size() - 1);
                    ip++;
                    action = "Match " + a;
                } else {
                    action = "ERROR: expected '" + top + "' but found " + describe(a);
                    stop = true;
                }
            } else {                                           // non-terminal on top: use table
                List<String> production = table.get(top).get(a);
                if (production == null) {
                    action = "ERROR: M[" + top + ", " + a + "] is empty - found " + describe(a)
                            + ", expected one of " + fmt(table.get(top).keySet());
                    stop = true;
                } else {
                    stack.remove(stack.size() - 1);
                    if (!production.get(0).equals(EPSILON))    // push RHS in reverse order
                        for (int i = production.size() - 1; i >= 0; i--) stack.add(production.get(i));
                    action = "Output " + prod(top, production);
                }
            }
            rows.add(new String[]{String.valueOf(rows.size() + 1), stackText, inputText, action});
            if (stop) break;
        }

        printTrace(rows);
        System.out.println(accepted ? "Result: ACCEPT" : "Result: REJECT (syntax error)");
        return accepted;
    }

    /** Splits input into terminals; spaces are optional, e.g. "(num-num)/num" works. */
    static List<String> tokenize(String input) {
        List<String> known = new ArrayList<>(terminals);
        known.remove(END);
        known.sort((x, y) -> y.length() - x.length());         // longest match first
        List<String> tokens = new ArrayList<>();
        int i = 0;
        while (i < input.length()) {
            if (Character.isWhitespace(input.charAt(i))) { i++; continue; }
            String match = null;
            for (String t : known) if (input.startsWith(t, i)) { match = t; break; }
            if (match == null) {                               // unknown: take a word or one char
                int j = i + 1;
                if (Character.isLetterOrDigit(input.charAt(i)))
                    while (j < input.length() && Character.isLetterOrDigit(input.charAt(j))) j++;
                match = input.substring(i, j);
            }
            tokens.add(match);
            i += match.length();
        }
        return tokens;
    }

    static String describe(String a) {
        return a.equals(END) ? "end of input ($)" : "'" + a + "'";
    }

    static void printTrace(List<String[]> rows) {
        String[] head = {"Step", "Stack", "Input", "Action"};
        int[] w = new int[4];
        for (int k = 0; k < 4; k++) w[k] = head[k].length();
        for (String[] r : rows) for (int k = 0; k < 3; k++) w[k] = Math.max(w[k], r[k].length());
        String f = "%-" + w[0] + "s | %-" + w[1] + "s | %-" + w[2] + "s | %s%n";
        System.out.printf(f, (Object[]) head);
        System.out.println("-".repeat(w[0] + w[1] + w[2] + 30));
        for (String[] r : rows) System.out.printf(f, (Object[]) r);
    }

    // =============================== Helpers =================================
    static String fmt(Collection<String> s) {
        return s.isEmpty() ? "∅" : "{ " + String.join(", ", s) + " }";
    }

    static String rhs(List<String> p) { return String.join(" ", p); }

    static String prod(String nt, List<String> p) { return nt + " -> " + rhs(p); }
}