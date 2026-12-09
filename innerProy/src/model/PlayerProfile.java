
package model;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the player profile.
 */
public final class PlayerProfile {

    /** Player ID stored as <code>UUID</code>. */
    private final UUID playerId;

    /** Display name stored as <code>String</code>. */
    private final String displayName;

    /** Profile image stored as <code>String</code>. */
    private final String profileImage;

    /** Created at stored as <code>long</code>. */
    private final long createdAt;

    /** Last seen stored as <code>long</code>. */
    private final long lastSeen;

    // CONSTRUCTOR

    /**
     * Creates a new <code>PlayerProfile</code>.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param displayName display name (<code>String</code>)
     * @param profileImage profile image (<code>String</code>)
     * @param createdAt created at (<code>long</code>)
     * @param lastSeen last seen (<code>long</code>)
     */
    public PlayerProfile(
            UUID playerId,
            String displayName,
            String profileImage,
            long createdAt,
            long lastSeen
    ) {

        this.playerId = Objects.requireNonNull(
                playerId, "playerId"
        );

        Objects.requireNonNull(
                displayName, "displayName"
        );

        if (displayName.isBlank()) {

            throw new IllegalArgumentException(
                    "Display name cannot be empty."
            );
        }

        if (createdAt < 0 || lastSeen < createdAt) {

            throw new IllegalArgumentException(
                    "Invalid profile timestamps."
            );
        }

        this.displayName = displayName.trim();
        this.profileImage = profileImage;
        this.createdAt = createdAt;
        this.lastSeen = lastSeen;
    }

    // GETTERS

    /**
     * Returns the player ID.
     * Reads <code>playerId</code>.
     *
     * @return the player ID
     */
    public UUID getPlayerId() {
        return playerId;
    }

    /**
     * Returns the display name.
     * Reads <code>displayName</code>.
     *
     * @return the display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns the profile image.
     * Reads <code>profileImage</code>.
     *
     * @return the profile image
     */
    public String getProfileImage() {
        return profileImage;
    }

    /**
     * Returns the created at.
     * Reads <code>createdAt</code>.
     *
     * @return the created at
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the last seen.
     * Reads <code>lastSeen</code>.
     *
     * @return the last seen
     */
    public long getLastSeen() {
        return lastSeen;
    }

    /**
     * Reports whether the profile image is present.
     *
     * @return whether the profile image is present
     */
    public boolean hasProfileImage() {

        return profileImage != null
                && !profileImage.isBlank();
    }

    // OBJECT METHODS

    /**
     * Tests equality with another object.
     *
     * @param object object (<code>Object</code>)
     * @return whether the objects are equal
     */
    @Override
    public boolean equals(Object object) {

        if (this == object) {
            return true;
        }

        if (!(object instanceof PlayerProfile other)) {
            return false;
        }

        return playerId.equals(other.playerId);
    }

    /**
     * Returns the result of <code>playerId.hashCode</code>.
     *
     * @return hash code of this object
     */
    @Override
    public int hashCode() {
        return playerId.hashCode();
    }

    /**
     * Returns a string representation of this object.
     *
     * @return string representation of this object
     */
    @Override
    public String toString() {

        return "PlayerProfile{" +
                "playerId=" + playerId +
                ", displayName='" + displayName + '\'' +
                ", profileImage='" + profileImage + '\'' +
                ", createdAt=" + createdAt +
                ", lastSeen=" + lastSeen +
                '}';
    }
}
