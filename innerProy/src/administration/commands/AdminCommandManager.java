
package administration.commands;

import administration.AdminService;
import Networking.server.LocalServerRegistry;

import administration.permission.AdminPermission;
import java.util.function.Supplier;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static administration.commands.AdminCommandResult
        .TerminalAction.*;

/**
 * Represents the admin command manager.
 */
public final class AdminCommandManager {

    /** Service stored as <code>AdminService</code>. */
    private final AdminService service;

    /** Achievement target stored as <code>Supplier&lt;AdminAchievementCommands&gt;</code>. */
    private final Supplier<AdminAchievementCommands> achievementTarget;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    /**
     * Creates a new <code>AdminCommandManager</code>.
     *
     * @param service service (<code>AdminService</code>)
     */
    public AdminCommandManager(AdminService service) {
        this(service, AdminAchievementCommands::forLocalProfile);
    }

    /**
     * Creates a new <code>AdminCommandManager</code>.
     *
     * @param service service (<code>AdminService</code>)
     * @param achievementTarget achievement target (<code>Supplier&lt;AdminAchievementCommands&gt;</code>)
     */
    public AdminCommandManager(
            AdminService service,
            Supplier<AdminAchievementCommands> achievementTarget
    ) {
        this.service = Objects.requireNonNull(service);
        this.achievementTarget = Objects.requireNonNull(achievementTarget);
    }

    // =====================================================
    // COMMAND EXECUTION
    // =====================================================

    /**
     * Executes the value or state handled by this method.
     *
     * @param input input (<code>String</code>)
     * @param context context (<code>AdminCommandContext</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     */
    public AdminCommandResult execute(

            String input,

            AdminCommandContext context
    ) {

        if (context == null) {

            return AdminCommandResult.expiredSession();
        }

        UUID token = context.token();

        UUID contextId = context.contextId();

        // Validate the session before interpreting input.

        if (!service.isSessionValid(token, contextId)) {

            return AdminCommandResult.expiredSession();
        }

        if (input == null || input.isBlank()) {

            return AdminCommandResult.success("");
        }

        String[] parts = input.strip().split("\\s+");

        AdminCommand command = AdminCommand.parse(parts[0])
                .orElse(null);

        String[] arguments = Arrays.copyOfRange(
                parts, 1, parts.length
        );

        if (command == null) {

            return AdminCommandResult.failure(

                    """

                    COMMAND NOT RECOGNIZED.

                    Type HELP to list available commands.

                    """
            );
        }
        boolean achievementCommand =
                command == AdminCommand.ACHIEVEMENTS
                        || command == AdminCommand.GRANT_ACHIEVEMENT
                        || command == AdminCommand.GRANT_ALL_ACHIEVEMENTS;

        boolean overrideCommand = switch (command) {
            case PAUSE, RESUME, INSPECT_HAND, REVEAL_SOLUTION, SET_DICE,
                 SET_TURN_TIME, TELEPORT, FORCE_WIN, KICK, COLLAPSE,
                 RESET_ACHIEVEMENTS -> true;
            default -> false;
        };
        if (!achievementCommand && !overrideCommand && arguments.length > 0) {
            return AdminCommandResult.failure(
                    "UNEXPECTED COMMAND ARGUMENTS."
            );
        }

        try {

            return switch (command) {

                case HELP ->

                        AdminCommandResult.success(
                                createHelp(context)
                        );

                case WHOAMI ->

                        AdminCommandResult.success(

                                service.getIdentityReport(

                                        token,

                                        contextId
                                )
                        );

                case STATUS ->

                        AdminCommandResult.success(

                                service.getStatus(

                                        token,

                                        contextId
                                )
                        );

                case PERMISSIONS ->

                        AdminCommandResult.success(

                                service.getPermissionReport(

                                        token,

                                        contextId
                                )
                        );

                case AUDIT ->

                        AdminCommandResult.success(

                                service.getAuditReport(

                                        token,

                                        contextId
                                )
                        );

                case SERVER ->

                        AdminCommandResult.success(

                                service.getServerReport(

                                        token,

                                        contextId
                                )
                        );

                case PLAYERS ->

                        AdminCommandResult.success(

                                service.getPlayersReport(

                                        token,

                                        contextId
                                )
                        );

                case MATCH ->

                        AdminCommandResult.success(

                                service.getMatchReport(

                                        token,

                                        contextId
                                )
                        );


                case CLEAR ->

                        AdminCommandResult.action(

                                "",

                                CLEAR
                        );

                case ACHIEVEMENTS,
                     GRANT_ACHIEVEMENT,
                     GRANT_ALL_ACHIEVEMENTS -> {

                    service.authorizeAchievementCommand(
                            token,
                            contextId
                    );

                    yield achievementTarget.get().execute(
                            command,
                            arguments
                    );
                }

                case PAUSE, RESUME, INSPECT_HAND, REVEAL_SOLUTION, SET_DICE,
                     SET_TURN_TIME, TELEPORT, FORCE_WIN, KICK, COLLAPSE ->
                    AdminCommandResult.success(LocalServerRegistry.executeAdminCommand(
                            service, token, contextId, command, arguments));
                case RESET_ACHIEVEMENTS -> {
                    service.authorizeTerminalCommand(token, contextId,
                            command.getRequiredPermission());
                    yield achievementTarget.get().execute(command, arguments);
                }
                case LOGOUT -> logout(context);

                case EXIT -> exit(context);
            };

        } catch (SecurityException exception) {

            // The session may have expired while the
            // command was being processed.

            if (!service.isSessionValid(token, contextId)) {

                return AdminCommandResult.expiredSession();
            }

            return AdminCommandResult.failure(

                    """

                    ========================================
                    ACCESS DENIED
                    ========================================

                    Insufficient administrative authority.

                    The requested operation is not
                    permitted for your current identity.

                    ========================================
                    """
            );
        }
        catch (IllegalArgumentException | IllegalStateException exception) {
            return AdminCommandResult.failure(exception.getMessage());
        }
        catch (Exception exception) {

            utils.AppLog.error(AdminCommandManager.class, "Administrative command failed unexpectedly.", exception);

            return AdminCommandResult.failure(
                    "ACHIEVEMENT OPERATION FAILED.\n"
                            + "Some changes may already be saved.\n"
                            + "Inspect the achievement directory and retry."
            );
        }
    }

    // =====================================================
    // AVAILABLE COMMANDS
    // =====================================================

    /**
     * Returns the available commands.
     *
     * @param context context (<code>AdminCommandContext</code>)
     * @return the available commands
     */
    public List<AdminCommand> getAvailableCommands(
            AdminCommandContext context
    ) {

        if (context == null) {

            return List.of();
        }

        if (!service.isSessionValid(

                context.token(),

                context.contextId()
        )) {

            return List.of();
        }

        try {

            Set<AdminPermission> permissions =
                    service.getAvailablePermissions(

                            context.token(),

                            context.contextId()
                    );

            return Arrays.stream(AdminCommand.values())

                    .filter(command ->

                            permissions.contains(

                                    command.getRequiredPermission()
                            )
                    )

                    .toList();

        } catch (SecurityException exception) {

            return List.of();
        }
    }

    // =====================================================
    // AUTOCOMPLETION
    // =====================================================

    /**
     * Returns the matching commands.
     *
     * @param prefix prefix (<code>String</code>)
     * @param context context (<code>AdminCommandContext</code>)
     * @return the matching commands
     */
    public List<String> getMatchingCommands(

            String prefix,

            AdminCommandContext context
    ) {

        String normalized = prefix == null

                ? ""

                : prefix.strip()
                .toUpperCase(Locale.ROOT);

        return getAvailableCommands(context)

                .stream()

                .map(AdminCommand::name)

                .filter(command ->
                        command.startsWith(normalized)
                )

                .toList();
    }

    // =====================================================
    // HELP DIRECTORY
    // =====================================================

    /**
     * Creates the help.
     *
     * @param context context (<code>AdminCommandContext</code>)
     * @return the resulting <code>String</code> value
     */
    private String createHelp(
            AdminCommandContext context
    ) {

        List<AdminCommand> commands =
                getAvailableCommands(context);

        if (commands.isEmpty()) {

            throw new SecurityException(
                    "Administrative session unavailable."
            );
        }

        StringBuilder output = new StringBuilder(

                """

                ========================================
                ADMINISTRATIVE COMMAND DIRECTORY
                ========================================

                """
        );

        for (AdminCommand command : commands) {

            output.append(

                    "%-14s %s%n".formatted(

                            command.name(),

                            command.getDescription()
                    )
            );
        }

        output.append(

                """

                ----------------------------------------

                    SERVER INSPECTION: AVAILABLE
                    GAME OVERRIDES: LOCAL HOST / PERMISSION CONTROLLED

                ========================================
                """
        );

        return output.toString();
    }

    // =====================================================
    // LOGOUT
    // =====================================================

    /**
     * Returns the result of the logout operation.
     *
     * @param context context (<code>AdminCommandContext</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     */
    private AdminCommandResult logout(
            AdminCommandContext context
    ) {

        boolean revoked = service.logout(

                context.token(),

                context.contextId()
        );

        if (!revoked) {

            return AdminCommandResult.expiredSession();
        }

        return AdminCommandResult.action(

                """

                REVOKING ADMINISTRATIVE CLEARANCE...

                SESSION TERMINATED.

                """,

                LOGOUT
        );
    }

    // =====================================================
    // EXIT
    // =====================================================

    /**
     * Returns the result of the exit operation.
     *
     * @param context context (<code>AdminCommandContext</code>)
     * @return the resulting <code>AdminCommandResult</code> value
     */
    private AdminCommandResult exit(
            AdminCommandContext context
    ) {

        boolean revoked = service.logout(

                context.token(),

                context.contextId()
        );

        if (!revoked) {

            return AdminCommandResult.expiredSession();
        }

        return AdminCommandResult.action(

                """

                TERMINATING ADMINISTRATIVE CONNECTION...

                SESSION REVOKED.
                CONNECTION TERMINATED.

                Goodbye, Architect.

                """,

                CLOSE
        );
    }
}
