/**
 * Secure, URL-friendly random IDs for Java 25+: a port of JavaScript
 * <a href="https://github.com/ai/nanoid">nanoid</a>.
 *
 * <p>The only exported package is {@code io.github.ajaygodbole7.jnanoid}. Its public
 * types are {@link io.github.ajaygodbole7.jnanoid.NanoId}, {@link io.github.ajaygodbole7.jnanoid.Alphabet}, and
 * {@link io.github.ajaygodbole7.jnanoid.RandomSourceException}; everything else
 * is package-private and may change between releases.
 *
 * <p>See {@code docs/DESIGN.md}, section 8.
 */
// "ajaygodbole7" is the owner's GitHub handle; javac's
// lint advises against trailing digits in module name components.
@SuppressWarnings("module")
module io.github.ajaygodbole7.jnanoid {
    exports io.github.ajaygodbole7.jnanoid;
}
