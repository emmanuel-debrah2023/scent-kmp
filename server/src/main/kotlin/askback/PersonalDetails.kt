package askback

private val link = Regex("""(?:https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
private val email = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
private val handle = Regex("""(?<!\w)@\w[\w.]*""")

// Phone and card numbers: seven digits or more, however they are spaced. A price keeps its £ or comma
// and a budget, size or year is far shorter.
private val longNumber = Regex("""(?<![\w£])\+?\(?\d(?:[ ().-]*\d){6,}""")
private val postcode = Regex("""\b[a-z]{1,2}\d[a-z\d]? ?\d[a-z]{2}\b""", RegexOption.IGNORE_CASE)
private val spaces = Regex("""\s+""")

// Email before handle, so the handle pattern never leaves an address half removed.
private val personal = listOf(link, email, handle, longNumber, postcode)

/**
 * The shopper's text without links, emails, @handles, phone and card numbers or UK postcodes, for
 * sending to a model. Patterns cannot reliably catch a person's name, so names are left in.
 */
fun String.withoutPersonalDetails(): String =
    personal
        .fold(this) { text, pattern -> pattern.replace(text, " ") }
        .replace(spaces, " ")
        .trim()
