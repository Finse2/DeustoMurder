// En esta clase ha colaborado ChatGPT.
package ui.tutorial;

import java.util.List;

/** A chapter is reading material plus an optional illustration, never a test. */
record TutorialPage(String title,String subtitle,String introduction,String detail,String note,String plate,String hint) {
    /** All stored as <code>List&lt;TutorialPage&gt;</code>. */
    static final List<TutorialPage> ALL=List.of(
            new TutorialPage("The sealed case","On the nature of the investigation",
                    "Somewhere within these walls, a crime has been committed. Three cards are hidden before the investigation begins: one suspect, one weapon and one room. Together they describe the truth.",
                    "The remaining evidence belongs to the investigators or is made public. Your task is to discover the hidden combination through movement, suggestions and deduction. A correct final accusation wins the case.",
                    "A suspicion is a possibility. Evidence is what makes it useful.","The sealed envelope","Touch the envelope to reveal an illustrative case."),
            new TutorialPage("The evidence","Private hands and public clues",
                    "Your four cards remain yours throughout the match. Click the face-down public evidence stack to unfold the remaining cards. Every detective can inspect these public clues.",
                    "Click a displayed card to inspect it, and fold the stack to return. Your own cards and private refutations remain separate from public clues. No known card can be part of the hidden solution.",
                    "Never discard a possibility simply because a rival stayed silent.","The public evidence stack","Click the stack to unfold the sample cards. Click FOLD to close it."),
            new TutorialPage("The crime scene","The rooms of Deusto",
                    "The board contains corridors and nine possible crime locations. Each room has designated entrances and positions where investigators can stand. The central accusation room is not a crime location.",
                    "Select destinations using the highlighted tiles during your turn. You cannot walk through walls or occupied corridor positions. Enter rooms through their designated entrances.",
                    "The central chamber is reserved for the final verdict.","Plan of the building","Touch a room or its entrance to examine it."),
            new TutorialPage("The turn","Order of an investigation",
                    "Only the current investigator may act. Start by rolling the dice or using an available secret passage. A normal move consumes your movement opportunity for that turn.",
                    "If you enter a valid room, you may make one suggestion there. You can finish your turn after rolling or using a passage, unless you are in the accusation room. Watch the timer.",
                    "Entering the accusation room commits you to a final accusation.","The order of events","Touch the engraving to replay the sequence of a turn."),
            new TutorialPage("The dice","Chance and movement",
                    "Two six-sided dice determine your movement allowance. In the actual match, press and hold the dice, then release them to roll. The sum limits the distance of your normal move.",
                    "You roll only once per turn. The highlighted positions account for the board and other pieces. You do not need to use every available step; choose a legal destination.",
                    "The example on this page is a demonstration, not a match roll.","A roll of the dice","Touch the dice to play the original game's rolling animation."),
            new TutorialPage("Follow the path","Movement through the corridors",
                    "A legal route connects your current position to a destination within your dice allowance. Corridors are traversed orthogonally; walls and other investigators can block the way.",
                    "In this example, the investigator follows a corridor towards CRAI and enters using the marked doorway. When you enter a room, the movement opportunity ends for the current turn.",
                    "A room entered during this turn may allow a suggestion.","The marked route","Touch the gold route to watch the investigator move."),
            new TutorialPage("Secret passages","A shortcut in the darkness",
                    "CRAI and Decanato are connected by a secret passage. Cafeteria and Maquinas form the other pair. These shortcuts are available when you begin your turn in one of the connected rooms.",
                    "Use the passage before rolling the dice. It replaces normal movement. You may then make a suggestion in the destination room and finish your turn without rolling.",
                    "A passage is an alternative to rolling, not an extra move.","The hidden connections","Touch CRAI, Decanato, Cafeteria or Maquinas to trace a passage."),
            new TutorialPage("A whispered suspicion","The art of refutation",
                    "Enter a room this turn to suggest a suspect, a weapon and that room. Only one suggestion is allowed. Starting inside a room does not count as entering it.",
                    "The first eligible rival with matching evidence refutes. If you hold several matching cards, choose one within 20 seconds or the remaining turn time, whichever is shorter. One match or timeout is handled automatically.",
                    "Only the investigator sees your chosen card. Silence is not proof.","Choose your evidence","Touch David or Teclado to seal one private reply. Try either freely."),
            new TutorialPage("The detective's notes","The discipline of deduction",
                    "Keep a record of the cards you know. Your own cards, the public clues and the cards privately shown to you can be excluded from the hidden solution. Mark confirmed information in the notebook.",
                    "Uncertain possibilities should remain open. A suggestion that nobody refutes is not automatically true. Eliminated players keep their cards hidden, even though they no longer take turns.",
                    "The notebook is a record of evidence, not a record of guesses.","An annotated notebook","Touch a line to mark or unmark a sample note."),
            new TutorialPage("The final accusation","The last door",
                    "When you enter the Sala de Acusación, you must make a final accusation during that turn. Choose a suspect, a weapon and a possible crime room. The central room itself is not a possible crime location.",
                    "If all three are correct, you win. If you are wrong, or time expires in the accusation room, you are eliminated. Being the last surviving investigator does not grant victory: the case still needs to be solved.",
                    "Read the evidence carefully before the final door closes.","The verdict","Touch either seal to see the two possible outcomes.")
    );
}
