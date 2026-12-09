package ui.chat;

import Networking.common.ChatChannel;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Represents the chat history.
 */
public final class ChatHistory {

    /** Max message length stored as <code>int</code>. */
    public static final int MAX_MESSAGE_LENGTH = 500;

    /**
     * Represents the data record for message.
     * @param sender sender (<code>String</code>)
     * @param text text (<code>String</code>)
     * @param time time (<code>LocalTime</code>)
     * @param channel channel (<code>ChatChannel</code>)
     * @param recipient recipient (<code>String</code>)
     */
    public record Message(
            String sender,
            String text,
            LocalTime time,
            ChatChannel channel,
            String recipient
    ) {

        /**
         * Creates a new <code>Message</code>.
         *
         * @param sender sender (<code>String</code>)
         * @param text text (<code>String</code>)
         * @param time time (<code>LocalTime</code>)
         */
        public Message(
                String sender,
                String text,
                LocalTime time
        ) {
            this(sender, text, time, ChatChannel.GENERAL, null);
        }
    }

    /** Messages stored as <code>List&lt;Message&gt;</code>. */
    private final List<Message> messages = new ArrayList<>();

    /** Listeners stored as <code>List&lt;Consumer&lt;Message&gt;&gt;</code>. */
    private final List<Consumer<Message>> listeners =
            new CopyOnWriteArrayList<>();

    /**
     * Returns the messages.
     * Delegates to <code>List.copyOf</code>.
     * Execution is synchronized on the method's monitor.
     *
     * @return the messages
     */
    public synchronized List<Message> getMessages() {
        return List.copyOf(messages);
    }

    // GET MESSAGES BY CHANNEL

    /**
     * Returns the messages.
     * Execution is synchronized on the method's monitor.
     *
     * @param channel channel (<code>ChatChannel</code>)
     * @return the messages
     */
    public synchronized List<Message> getMessages(
            ChatChannel channel
    ) {

        List<Message> result = new ArrayList<>();

        for (Message message : messages) {

            if (message.channel() == channel) {
                result.add(message);
            }
        }

        return List.copyOf(result);
    }

    // GET PRIVATE CONVERSATION

    /**
     * Returns the private messages.
     * Execution is synchronized on the method's monitor.
     *
     * @param localPlayer local player (<code>String</code>)
     * @param otherPlayer other player (<code>String</code>)
     * @return the private messages
     */
    public synchronized List<Message> getPrivateMessages(
            String localPlayer,
            String otherPlayer
    ) {

        List<Message> result = new ArrayList<>();

        for (Message message : messages) {

            if (message.channel() != ChatChannel.PRIVATE) {
                continue;
            }

            boolean sent =
                    Objects.equals(message.sender(), localPlayer)
                            && Objects.equals(message.recipient(), otherPlayer);

            boolean received =
                    Objects.equals(message.sender(), otherPlayer)
                            && Objects.equals(message.recipient(), localPlayer);

            if (sent || received) {
                result.add(message);
            }
        }

        return List.copyOf(result);
    }

    // GENERAL MESSAGE

    /**
     * Adds the value or state handled by this method.
     * Delegates to <code>add</code>.
     *
     * @param sender sender (<code>String</code>)
     * @param text text (<code>String</code>)
     * @return the resulting <code>Message</code> value
     */
    public Message add(String sender, String text) {

        return add(
                sender,
                text,
                ChatChannel.GENERAL,
                null
        );
    }

    // CHANNEL MESSAGE

    /**
     * Adds the value or state handled by this method.
     *
     * @param sender sender (<code>String</code>)
     * @param text text (<code>String</code>)
     * @param channel channel (<code>ChatChannel</code>)
     * @param recipient recipient (<code>String</code>)
     * @return the resulting <code>Message</code> value
     */
    public Message add(
            String sender,
            String text,
            ChatChannel channel,
            String recipient
    ) {

        String clean = normalize(text);

        if (sender == null || sender.isBlank()) {

            throw new IllegalArgumentException(
                    "El remitente no puede estar vacío"
            );
        }

        Objects.requireNonNull(channel);

        if (channel == ChatChannel.PRIVATE) {

            if (recipient == null || recipient.isBlank()) {

                throw new IllegalArgumentException(
                        "El destinatario no puede estar vacío"
                );
            }

            recipient = recipient.trim();

        } else {
            recipient = null;
        }

        Message message = new Message(
                sender.trim(),
                clean,
                LocalTime.now(),
                channel,
                recipient
        );

        synchronized (this) {
            messages.add(message);
        }

        for (Consumer<Message> listener : listeners) {
            listener.accept(message);
        }

        return message;
    }

    // LISTENERS

    /**
     * Adds the listener.
     * Delegates to <code>listeners.add</code>.
     *
     * @param listener listener to use for notifications
     */
    public void addListener(Consumer<Message> listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /**
     * Removes the listener.
     * Delegates to <code>listeners.remove</code>.
     *
     * @param listener listener to use for notifications
     */
    public void removeListener(Consumer<Message> listener) {
        listeners.remove(listener);
    }

    // MESSAGE VALIDATION

    /**
     * Returns the result of the normalize operation.
     *
     * @param text text (<code>String</code>)
     * @return the resulting <code>String</code> value
     */
    public static String normalize(String text) {

        if (text == null || text.isBlank()) {

            throw new IllegalArgumentException(
                    "El mensaje no puede estar vacío"
            );
        }

        String clean = text.strip();

        if (clean.length() > MAX_MESSAGE_LENGTH) {

            throw new IllegalArgumentException(
                    "Máximo " + MAX_MESSAGE_LENGTH
                            + " caracteres por mensaje"
            );
        }

        return clean;
    }
}