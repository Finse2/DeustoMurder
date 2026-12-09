package game.ai.model;

import java.util.*;

/**
 * Represents the card catalogue.
 */
public final class CardCatalogue {
    /** Groups stored as <code>Map&lt;CardKind, List&lt;CardRef&gt;&gt;</code>. */
    private final Map<CardKind, List<CardRef>> groups;
    /** Cards stored as <code>Set&lt;CardRef&gt;</code>. */
    private final Set<CardRef> cards;

    /**
     * Creates a new <code>CardCatalogue</code>.
     *
     * @param source source (<code>Collection&lt;CardRef&gt;</code>)
     */
    public CardCatalogue(Collection<CardRef> source) {
        Objects.requireNonNull(source);
        // El constructor exige una colección de origen no nula.
        // El EnumMap utiliza las categorías de CardKind como claves y se
        // inicializa con una lista para cada valor del enum.
        // El LinkedHashSet conserva el orden de incorporación al comprobar
        // cartas repetidas.
        // Una carta nula no puede incorporarse al catálogo.
        // La comprobación de duplicados se realiza antes de añadir la carta a
        // su grupo.
        // Cada referencia se incorpora únicamente a la categoría que indica su
        // propio tipo.
        // Las cartas se indexan por categoría para consultar sospechosos, armas y salas por separado.
        // El conjunto de cartas únicas permite comprobar su pertenencia al catálogo.
        EnumMap<CardKind, List<CardRef>> map = new EnumMap<>(CardKind.class);
        for (CardKind kind : CardKind.values()) map.put(kind, new ArrayList<>());
        LinkedHashSet<CardRef> unique = new LinkedHashSet<>();
        for (CardRef card : source) {
            Objects.requireNonNull(card);
            if (!unique.add(card)) throw new IllegalArgumentException("Duplicate card: " + card);
            map.get(card.kind()).add(card);
        }
        // La verificación de categorías se realiza después de recorrer todo el
        // origen.
        // Una categoría vacía impediría formular las combinaciones completas
        // de cartas y se rechaza al construir el catálogo.
        // List.copyOf impide modificar cada grupo a través de su referencia
        // pública.
        // Los envoltorios unmodifiableMap y unmodifiableSet protegen las
        // estructuras que se publican al finalizar. cards(kind) permite
        // consultar directamente un grupo y all devuelve el conjunto general.
        // El mapa se construye localmente antes de asignarlo al campo final
        // groups.
        // El conjunto cards se construye a partir del conjunto de referencias
        // únicas.
        // El acceso a una categoría nula se rechaza mediante
        // Objects.requireNonNull.
        // Una referencia no registrada devuelve falso al comprobar su
        // pertenencia.
        // Todas las categorías deben disponer de al menos una carta para construir teorías.
        // Las listas se convierten en colecciones de solo lectura una vez completado el catálogo.
        for (CardKind kind : CardKind.values()) {
            if (map.get(kind).isEmpty()) throw new IllegalArgumentException("Missing " + kind);
            map.put(kind, List.copyOf(map.get(kind)));
        }
        groups = Collections.unmodifiableMap(map);
        cards = Collections.unmodifiableSet(unique);
    }
    /**
     * Returns the result of the cards operation.
     * Delegates to <code>groups.get</code>.
     *
     * @param kind kind (<code>CardKind</code>)
     * @return the resulting <code>List&lt;CardRef&gt;</code> value
     */
    public List<CardRef> cards(CardKind kind) { return groups.get(Objects.requireNonNull(kind)); }
    /**
     * Returns the result of the all operation.
     * Reads <code>cards</code>.
     *
     * @return the resulting <code>Set&lt;CardRef&gt;</code> value
     */
    public Set<CardRef> all() { return cards; }
    /**
     * Returns the result of the contains operation.
     * Delegates to <code>cards.contains</code>.
     *
     * @param card card (<code>CardRef</code>)
     * @return the result of the check
     */
    public boolean contains(CardRef card) { return cards.contains(card); }
    // La búsqueda de sala se limita a CardKind.ROOM para no confundir
    // nombres de cartas de otras categorías.
    // Si el nombre recibido es nulo, no se intenta compararlo con las
    // cartas.
    // La comparación ignora diferencias de mayúsculas y minúsculas.
    // findFirst devuelve la primera referencia que coincide o un Optional
    // vacío. contains(CardRef) consulta el conjunto de referencias
    // registradas.
    // La variante que recibe Theory verifica que todas sus cartas
    // pertenezcan al catálogo, no que la teoría sea la solución del caso.
    // Relaciona el nombre de una sala del tablero con su representación como carta.
    // Devuelve un resultado vacío si esa sala no forma parte del catálogo de investigación.
    /**
     * Returns the result of the room operation.
     *
     * @param name name (<code>String</code>)
     * @return the resulting <code>Optional&lt;CardRef&gt;</code> value
     */
    public Optional<CardRef> room(String name) {
        if (name == null) return Optional.empty();
        return cards(CardKind.ROOM).stream().filter(c -> c.name().equalsIgnoreCase(name)).findFirst();
    }
    /**
     * Returns the result of the contains operation.
     *
     * @param theory theory (<code>Theory</code>)
     * @return the result of the check
     */
    public boolean contains(Theory theory) { return theory.cards().stream().allMatch(cards::contains); }
}
