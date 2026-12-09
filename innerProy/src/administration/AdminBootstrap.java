
package administration;

import administration.authentication.AdminAuthenticator;
import administration.permission.AdminRole;
import administration.permission.PermissionManager;

import javax.swing.*;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.FutureTask;

/**
 * Represents the admin bootstrap.
 */
public final class AdminBootstrap {

    /** Enable property stored as <code>String</code>. */
    public static final String ENABLE_PROPERTY =
            "deustomurder.localAdmin";

    /**
     * Creates a new <code>AdminBootstrap</code>.
     */
    private AdminBootstrap() {
    }

    // TRUSTED LOCAL ACCOUNT PROVISIONING

    /**
     * Creates the local service.
     *
     * @param password password (<code>char[]</code>)
     * @return the resulting <code>AdminService</code> value
     */
    public static AdminService createLocalService(
            char[] password
    ) {

        AdminAuthenticator authenticator =
                new AdminAuthenticator();

        AdminIdentity root = new AdminIdentity(
                "000",
                "FINSE",
                AdminRole.ROOT,
                true
        );

        authenticator.registerAccount(root, password);

        return new AdminService(
                authenticator,
                new PermissionManager(),
                new AdminAuditLog()
        );
    }

    // OPTIONAL DEVELOPER STARTUP

    /**
     * Returns the result of the provision if requested operation.
     *
     * @return the resulting <code>Optional&lt;AdminService&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public static Optional<AdminService>
    provisionIfRequested() throws Exception {

        if (!Boolean.getBoolean(ENABLE_PROPERTY)) {

            return Optional.empty();
        }

        FutureTask<char[]> prompt =
                new FutureTask<>(
                        AdminBootstrap::requestPassword
                );

        SwingUtilities.invokeAndWait(prompt);

        char[] password = prompt.get();

        if (password == null) {

            return Optional.empty();
        }

        try {

            return Optional.of(
                    createLocalService(password)
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    // PRIVATE PASSWORD INPUT

    /**
     * Returns the result of the request password operation.
     *
     * @return the resulting <code>char[]</code> value
     */
    private static char[] requestPassword() {

        JPasswordField passwordField =
                new JPasswordField(24);

        JPasswordField confirmationField =
                new JPasswordField(24);

        JPanel panel = new JPanel(
                new GridLayout(0, 1, 0, 8)
        );

        panel.add(new JLabel(
                "Provision local Architect 000 account"
        ));

        panel.add(new JLabel(
                "Password (16–256 characters):"
        ));

        panel.add(passwordField);

        panel.add(new JLabel("Confirm password:"));

        panel.add(confirmationField);

        int result = JOptionPane.showConfirmDialog(
                null,
                panel,
                "Local administrative setup",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        char[] password = passwordField.getPassword();

        char[] confirmation =
                confirmationField.getPassword();

        boolean accepted = false;

        try {

            if (result != JOptionPane.OK_OPTION) {

                return null;
            }

            if (password.length < 16
                    || password.length > 256
                    || !Arrays.equals(
                    password,
                    confirmation
            )) {

                JOptionPane.showMessageDialog(
                        null,
                        "Passwords must match and contain "
                                + "16–256 characters.",
                        "Administrative setup cancelled",
                        JOptionPane.ERROR_MESSAGE
                );

                return null;
            }

            accepted = true;

            return password;

        } finally {

            passwordField.setText("");
            confirmationField.setText("");

            Arrays.fill(confirmation, '\0');

            if (!accepted) {

                Arrays.fill(password, '\0');
            }
        }
    }
}
