package achievements;

import utils.JDBC.DAO.AchievementDefinition;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Represents the achievement catalogue.
 */
public final class AchievementCatalogue {

    /** Catalogue path stored as <code>String</code>. */
    private static final String CATALOGUE_PATH =
            "src/game/achievements/data/AchievementsCatalog.csv";

    // ULTRA SECRET ACHIEVEMENT CODES

    /** Its been 84 years stored as <code>String</code>. */
    public static final String ITS_BEEN_84_YEARS =
            "ITS_BEEN_84_YEARS";

    /** The ultimate betrayal stored as <code>String</code>. */
    public static final String THE_ULTIMATE_BETRAYAL =
            "THE_ULTIMATE_BETRAYAL";

    /** Probability has left the chat stored as <code>String</code>. */
    public static final String PROBABILITY_HAS_LEFT_THE_CHAT =
            "PROBABILITY_HAS_LEFT_THE_CHAT";

    /** Luck of the gods stored as <code>String</code>. */
    public static final String LUCK_OF_THE_GODS =
            "LUCK_OF_THE_GODS";

    // ACHIEVEMENT TIER METADATA

    /**
     * Represents the data record for tier.
     * @param level level (<code>AchievementLevel</code>)
     * @param name name (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param requirement requirement (<code>long</code>)
     */
    public record Tier(
            AchievementLevel level,
            String name,
            String description,
            long requirement
    ) {}

    // COMPLETE ACHIEVEMENT ENTRY

    /**
     * Represents the data record for entry.
     * @param catalogueId catalogue ID (<code>String</code>)
     * @param code code (<code>String</code>)
     * @param category category (<code>String</code>)
     * @param name name (<code>String</code>)
     * @param description description (<code>String</code>)
     * @param hidden hidden (<code>boolean</code>)
     * @param tiers tiers (<code>List&lt;Tier&gt;</code>)
     * @param iconPath icon path (<code>String</code>)
     */
    public record Entry(
            String catalogueId,
            String code,
            String category,
            String name,
            String description,
            boolean hidden,
            List<Tier> tiers,
            String iconPath
    ) {

        /**
         * Creates a new <code>Entry</code>.
         * Updates <code>tiers</code>.
         *
         * @param catalogueId catalogue ID (<code>String</code>)
         * @param code code (<code>String</code>)
         * @param category category (<code>String</code>)
         * @param name name (<code>String</code>)
         * @param description description (<code>String</code>)
         * @param hidden hidden (<code>boolean</code>)
         * @param tiers tiers (<code>List&lt;Tier&gt;</code>)
         * @param iconPath icon path (<code>String</code>)
         */
        public Entry {
            tiers = List.copyOf(tiers);
        }

        /**
         * Reports whether single level applies.
         *
         * @return whether single level applies
         */
        public boolean isSingleLevel() {
            return tiers.size() == 1;
        }

        /**
         * Returns the highest level.
         *
         * @return the highest level
         */
        public AchievementLevel getHighestLevel() {
            return tiers.getLast().level();
        }

        /**
         * Returns the tier.
         *
         * @param level level (<code>AchievementLevel</code>)
         * @return the tier
         */
        public Optional<Tier> getTier(
                AchievementLevel level
        ) {
            return tiers.stream()
                    .filter(tier -> tier.level() == level)
                    .findFirst();
        }

        /**
         * Returns the requirement.
         *
         * @param level level (<code>AchievementLevel</code>)
         * @return the requirement
         */
        public Long getRequirement(
                AchievementLevel level
        ) {
            return getTier(level)
                    .map(Tier::requirement)
                    .orElse(null);
        }

        /**
         * Converts this value to definition.
         *
         * @return the resulting <code>AchievementDefinition</code> value
         */
        public AchievementDefinition toDefinition() {

            return new AchievementDefinition(
                    code,
                    name,
                    description,
                    hidden,

                    getRequirement(AchievementLevel.BRONZE),
                    getRequirement(AchievementLevel.GOLD),
                    getRequirement(AchievementLevel.DIAMOND),
                    getRequirement(AchievementLevel.CHAMP),

                    iconPath
            );
        }
    }

    // ATTRIBUTES

    /** Entries stored as <code>Map&lt;String, Entry&gt;</code>. */
    private final Map<String, Entry> entries;

    // CONSTRUCTORS

    /**
     * Creates a new <code>AchievementCatalogue</code>.
     *
     * @throws IOException if an input or output operation fails
     */
    public AchievementCatalogue() throws IOException {
        this(resolveCataloguePath());
    }
    /**
     * Creates a new <code>AchievementCatalogue</code>.
     * Updates <code>this.entries</code>.
     *
     * @param path path (<code>Path</code>)
     * @throws IOException if an input or output operation fails
     */
    public AchievementCatalogue(Path path)
            throws IOException {
        this.entries = loadCatalogue(path);
    }

    // LOCATE CATALOGUE

    /**
     * Resolves the catalogue path.
     *
     * @return the resulting <code>Path</code> value
     * @throws IOException if an input or output operation fails
     */
    private static Path resolveCataloguePath() throws IOException {

        Path[] candidates = {
                utils.AppPaths.resolve("innerProy", CATALOGUE_PATH),
                utils.AppPaths.resolve(CATALOGUE_PATH)
        };

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        throw new IOException("Achievement catalogue could not be located.");
    }

    // LOAD CATALOGUE

    /**
     * Loads the catalogue.
     *
     * @param path path (<code>Path</code>)
     * @return the resulting <code>Map&lt;String, Entry&gt;</code> value
     * @throws IOException if an input or output operation fails
     */
    private Map<String, Entry> loadCatalogue(Path path) throws IOException {

        Map<String, Entry> result = new LinkedHashMap<>();

        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            throw new IOException("Achievement catalogue is empty.");
        }

        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }

            List<String> columns = parseCsvLine(line);
            if (columns.size() != 20) {
                throw new IOException("Invalid catalogue row: " + (i + 1));
            }
            Entry entry = createEntry(columns);

            if (result.putIfAbsent(
                    entry.code(), entry
            ) != null) {
                throw new IOException("Duplicate achievement: " + entry.code());
            }
        }

        if (result.size() != 44) {
            throw new IOException(
                    "Expected 44 achievement families, found "
                            + result.size()
            );
        }

        return Collections.unmodifiableMap(result);
    }

    // CREATE ACHIEVEMENT ENTRY

    /**
     * Creates the entry.
     *
     * @param row row (<code>List&lt;String&gt;</code>)
     * @return the resulting <code>Entry</code> value
     * @throws IOException if an input or output operation fails
     */
    private Entry createEntry(List<String> row) throws IOException {

        String catalogueId = row.get(0);
        int number;
        try {
            number = Integer.parseInt(catalogueId.split("_")[1]);
        } catch (RuntimeException e) {
            throw new IOException(
                    "Invalid achievement ID: " + catalogueId, e
            );
        }

        String code = resolveCode(number);

        String category = row.get(1);
        String name = row.get(2);
        String description = row.get(3);

        boolean hidden = Boolean.parseBoolean(row.get(4));

        List<Tier> tiers = new ArrayList<>();

        if (number <= 40) {
            AchievementType type = AchievementType.valueOf(code);

            AchievementLevel[] levels = {

                    AchievementLevel.BRONZE,
                    AchievementLevel.GOLD,
                    AchievementLevel.DIAMOND,
                    AchievementLevel.CHAMP
            };

            for (int i = 0; i < levels.length; i++) {
                int column = 6 + i * 3;
                tiers.add(new Tier(
                        levels[i],
                        row.get(column),
                        row.get(column + 1),
                        type.getRequirement(levels[i])
                ));
            }

        } else {

            // Ultra-secret achievements have one level.
            // Their progress is measured in completed feats.

            tiers.add(new Tier(
                    AchievementLevel.CHAMP,
                    row.get(18),
                    row.get(19),
                    number == 44 ? 5 : 1
            ));
        }

        return new Entry(
                catalogueId,
                code,
                category,
                name,
                description,
                hidden,
                tiers,
                resolveIconPath(code)
        );
    }

    // MAP CSV IDS TO EXISTING DATABASE CODES

    /**
     * Resolves the code.
     *
     * @param number number (<code>int</code>)
     * @return the resulting <code>String</code> value
     * @throws IOException if an input or output operation fails
     */
    private String resolveCode(int number) throws IOException {

        return switch (number) {

            case 1 -> "WIN_GAMES";
            case 2 -> "FIRST_ROUND_WIN";
            case 3 -> "WIN_WITHIN_5_TURNS";
            case 4 -> "WIN_WITH_NO_MORE_THAN_3_SUGGESTIONS";
            case 5 -> "CONSECUTIVE_WINS";
            case 6 -> "WIN_GAMES_LASTING_MORE_THAN_30_ROUNDS";

            case 7 -> "TOTAL_TILES_MOVES";
            case 8 -> "VISIT_EVERY_ROOM_IN_A_MATCH";
            case 9 -> "ENTER_THE_SAME_ROOM_5_TIMES_IN_ONE_MATCH";
            case 10 -> "ROLL_DOUBLE_SIXES";
            case 11 -> "ROLL_DOUBLE_ONES";
            case 12 -> "ROLL_DOUBLE_ONES_3_TIMES_IN_ONE_MATCH";

            case 13 -> "HOST_COMPLETED_GAMES";
            case 14 -> "PLAY_MATCHES_WITH_A_FULL_LOBBY";
            case 15 -> "REVEAL_CARDS_TO_OPPONENTS";
            case 16 -> "WIN_WITHOUT_REVEALING_ANY_CARDS";
            case 17 -> "DEFEAT_THE_SAME_OPPONENT";
            case 18 -> "DEFEAT_THE_PREVIOUS_MATCH_WINNER";

            case 19 -> "MAKE_INCORRECT_FINAL_ACCUSATIONS";
            case 20 -> "CONSECUTIVE_LOSSES";
            case 21 -> "MAKE_AN_ACCUSATION_WITH_EXACTLY_2_CORRECT_CARDS";
            case 22 -> "MAKE_AN_ACCUSATION_WITH_ALL_3_CARDS_WRONG";
            case 23 -> "INCORRECTLY_ACCUSE_IN_YOUR_FIRST_TURN";

            case 24 -> "TOTAL_COMPLETED_MATCHES";
            case 25 -> "TOTAL_SUGGESTIONS_MADE";
            case 26 -> "TOTAL_FINAL_ACCUSATIONS";
            case 27 -> "DISTINCT_OPPONENTS_PLAYED_AGAINST";
            case 28 -> "TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED";

            case 29 -> "MIND_READER";
            case 30 -> "THE_BROKEN_RECORD";
            case 31 -> "ONE_ROOM_WONDER";
            case 32 -> "THE_IMPOSTOR";

            case 33 -> "SELF_INCRIMINATION";
            case 34 -> "THE_WORST_SUGGESTION";
            case 35 -> "THE_PARROT";
            case 36 -> "EVERYONE_SUSPECTS_ME";

            case 37 -> "THE_NUMBER_SEVEN";
            case 38 -> "PERFECTLY_BALANCED";
            case 39 -> "AGAINST_ALL_ODDS";
            case 40 -> "THE_UNSOLVED_CASE";

            case 41 -> ITS_BEEN_84_YEARS;
            case 42 -> THE_ULTIMATE_BETRAYAL;
            case 43 -> PROBABILITY_HAS_LEFT_THE_CHAT;
            case 44 -> LUCK_OF_THE_GODS;

            default -> throw new IOException(
                    "Unknown achievement number: " + number
            );
        };
    }

    // RESOLVE ACHIEVEMENT ICONS

    /**
     * Resolves the icon path.
     *
     * @param code code (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    private String resolveIconPath(String code) {

        String filename = switch (code) {

            case "TOTAL_TILES_MOVES" -> "TOTAL TILES MOVES.png";

            case "VISIT_EVERY_ROOM_IN_A_MATCH" -> "VISIT_EVERY_ROOM_IN_ONE_MATCH.png";

            case "MAKE_INCORRECT_FINAL_ACCUSATIONS" -> "INCORRECT_FINAL_ACCUSATIONS.png";

            default -> code + ".png";
        };

        String relativePath = "ressources/Achievements_Images/icons/" + filename;

        if (Files.isRegularFile(
                utils.AppPaths.resolve("innerProy", relativePath)
        )) {
            return relativePath;
        }

        if (Files.isRegularFile(utils.AppPaths.resolve(relativePath))) {
            return relativePath;
        }
        return null;
    }

    // CSV PARSER
    // Supports quoted commas and escaped quotation marks.

    /**
     * Parses the csv line.
     *
     * @param line line (<code>String</code>)
     * @return the resulting <code>List&lt;String&gt;</code> value
     * @throws IOException if an input or output operation fails
     */
    private List<String> parseCsvLine(String line) throws IOException {

        List<String> result = new ArrayList<>();

        StringBuilder field = new StringBuilder();

        boolean quoted = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted
                        && i + 1 < line.length()
                        && line.charAt(i + 1) == '"') {

                    field.append('"');
                    i++;

                } else {
                    quoted = !quoted;
                }

            } else if (c == ',' && !quoted) {
                result.add(field.toString().trim());
                field.setLength(0);

            } else {
                field.append(c);
            }
        }

        if (quoted) {
            throw new IOException(
                    "Unclosed quoted CSV field."
            );
        }
        result.add(field.toString().trim());
        return result;
    }

    // RETRIEVE ACHIEVEMENTS

    /**
     * Finds the value or state handled by this method.
     * Delegates to <code>Optional.ofNullable</code>.
     *
     * @param code code (<code>String</code>)
     * @return the resulting <code>Optional&lt;Entry&gt;</code> value
     */
    public Optional<Entry> find(String code) {
        return Optional.ofNullable(entries.get(code));
    }

    /**
     * Returns the result of the require operation.
     *
     * @param code code (<code>String</code>)
     * @return the resulting <code>Entry</code> value
     */
    public Entry require(String code) {
        return find(code).orElseThrow(() ->
                new IllegalArgumentException("Unknown achievement: " + code));
    }

    /**
     * Returns the result of the require operation.
     * Delegates to <code>require</code>.
     *
     * @param type type (<code>AchievementType</code>)
     * @return the resulting <code>Entry</code> value
     */
    public Entry require(AchievementType type) {
        return require(type.getCode());
    }

    /**
     * Returns the all.
     * Delegates to <code>List.copyOf</code>.
     *
     * @return the all
     */
    public List<Entry> getAll() {
        return List.copyOf(entries.values());
    }

    /**
     * Returns the by category.
     *
     * @param category category (<code>String</code>)
     * @return the by category
     */
    public List<Entry> getByCategory(String category) {

        return entries.values().stream()
                .filter(entry -> entry.category().equalsIgnoreCase(category))
                .toList();
    }

    /**
     * Returns the hidden achievements.
     *
     * @return the hidden achievements
     */
    public List<Entry> getHiddenAchievements() {
        return entries.values().stream()
                .filter(Entry::hidden)
                .toList();
    }

    /**
     * Returns the public achievements.
     *
     * @return the public achievements
     */
    public List<Entry> getPublicAchievements() {

        return entries.values().stream()
                .filter(entry -> !entry.hidden())
                .toList();
    }

    /**
     * Returns the family count.
     * Delegates to <code>entries.size</code>.
     *
     * @return the family count
     */
    public int getFamilyCount() {
        return entries.size();
    }

    /**
     * Returns the milestone count.
     *
     * @return the milestone count
     */
    public int getMilestoneCount() {

        return entries.values().stream()
                .mapToInt(entry -> entry.tiers().size())
                .sum();
    }

    /**
     * Returns the collectible milestone count.
     *
     * @return the collectible milestone count
     */
    public int getCollectibleMilestoneCount() {

        return entries.values().stream()
                .filter(entry -> !entry.code().equals(
                        AchievementType
                                .TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED
                                .getCode()
                ))
                .mapToInt(entry -> entry.tiers().size())
                .sum();
    }

    /**
     * Returns the definitions.
     *
     * @return the definitions
     */
    public List<AchievementDefinition> getDefinitions() {

        return entries.values().stream()
                .map(Entry::toDefinition)
                .toList();
    }

    /* public static void main(String[] args) throws IOException {
        AchievementCatalogue catalogue = new AchievementCatalogue();

        System.out.println(
                "Families: " + catalogue.getFamilyCount()
        );

        System.out.println(
                "Milestones: " + catalogue.getMilestoneCount()
        );

        System.out.println(
                "Public: " + catalogue.getPublicAchievements().size()
        );

        System.out.println(
                "Hidden: " + catalogue.getHiddenAchievements().size()
        );

        System.out.println(
                "Collectible: " + catalogue.getCollectibleMilestoneCount()
        );

// Validate all database definitions.
        catalogue.getDefinitions();

        System.out.println("Catalogue validated successfully.");
    }
*/
}