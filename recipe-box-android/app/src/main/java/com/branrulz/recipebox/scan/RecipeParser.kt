package com.branrulz.recipebox.scan

import com.branrulz.recipebox.data.Recipe

/**
 * Turns the raw text read from a photo or PDF into a recipe card draft.
 *
 * Text recognition gives back lines in reading order but knows nothing about
 * recipes, and it breaks long sentences across lines. This looks for the usual
 * landmarks ("Ingredients", "Directions", "Serves 4", numbered steps,
 * quantities like "2 cups") and sorts the lines. The person always checks the
 * result before it's saved, so a good guess is the goal, not perfection.
 *
 * Plain Kotlin, so it's unit-tested on a computer (RecipeParserTest).
 */
object RecipeParser {

    private enum class Section { HEADER, INGREDIENTS, STEPS, NOTES }

    private val ingredientsHeader = Regex(
        """^(ingredients?|ingredient list|you('| wi)ll need|what you('| wi)ll need|what you need|shopping list)\s*:?$""",
        RegexOption.IGNORE_CASE,
    )
    private val stepsHeader = Regex(
        """^(directions?|instructions?|method|preparation|prep(aration)? method|steps|how to make( it)?|to make|procedure)\s*:?$""",
        RegexOption.IGNORE_CASE,
    )
    /** "Notes", "Tips:" or "Note: use cold butter" (needs a colon if text follows, so "Tip the batter…" isn't a heading). */
    private val notesHeader = Regex("""^(notes?|tips?|cook'?s notes?|variations?|chef'?s notes?)\s*(?::\s*(.*))?$""", RegexOption.IGNORE_CASE)

    private val servingsRe = Regex("""\b(serves|servings?|yields?|makes|portions?)\b\s*:?\s*([^|•·]{1,30})""", RegexOption.IGNORE_CASE)
    private val timeRe = Regex(
        """\b(total time|ready in|cook(ing)? time|prep(aration)? time|time)\b\s*:?\s*([0-9][^|•·]{0,30})""",
        RegexOption.IGNORE_CASE,
    )

    private const val FRACTIONS = "½⅓⅔¼¾⅕⅖⅗⅘⅙⅚⅛⅜⅝⅞"
    private val units = listOf(
        "cups?", "c\\.", "tbsps?\\.?", "tablespoons?", "tsps?\\.?", "teaspoons?", "oz\\.?", "ounces?", "lbs?\\.?", "pounds?",
        "g", "grams?", "kg", "ml", "l", "liters?", "litres?", "pinch(es)?", "dash(es)?", "cloves?", "cans?", "jars?",
        "packages?", "pkgs?\\.?", "sticks?", "slices?", "large", "medium", "small", "handful", "bunch(es)?", "quarts?",
        "pints?", "sprigs?", "heads?", "stalks?",
    ).joinToString("|")
    private val startsWithQuantity = Regex("""^(\d+([./]\d+)?|[$FRACTIONS]|\d+\s*[$FRACTIONS]|a |an |one |two |three |half |some |few )""", RegexOption.IGNORE_CASE)
    private val hasUnit = Regex("""\b($units)\b""", RegexOption.IGNORE_CASE)
    private val stepNumber = Regex("""^(step\s*)?(\d{1,2})\s*[.):\-]\s*|^step\s*(\d{1,2})\s*:?\s*""", RegexOption.IGNORE_CASE)
    private val bullet = Regex("""^[•·\-*–—▢□☐○●◦>]+\s*""")
    private val cookingVerbs = Regex(
        """^(preheat|heat|mix|stir|add|combine|whisk|bake|cook|place|pour|bring|remove|serve|let|season|cut|chop|slice|melt|beat|fold|transfer|cover|simmer|boil|drain|spread|sprinkle|grease|line|roll|knead|blend|in a|in another|on a|using|meanwhile|once|when|after|while|top|garnish|set|turn|reduce|return|repeat|divide|shape|form|fry|saute|sauté|roast|grill|toss|refrigerate|chill|cool|allow|rinse|wash|peel|dice|mince|marinate|brush|arrange)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawText: String): Recipe {
        val lines = rawText
            .replace(' ', ' ')
            .lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() && !isJunk(it) }

        var title = ""
        var servings = ""
        var time = ""
        val header = mutableListOf<String>()
        val ingredients = mutableListOf<String>()
        val steps = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var sawSectionHeaders = false

        var section = Section.HEADER
        for (line in lines) {
            when {
                ingredientsHeader.matches(line) -> { section = Section.INGREDIENTS; sawSectionHeaders = true; continue }
                stepsHeader.matches(line) -> { section = Section.STEPS; sawSectionHeaders = true; continue }
            }
            val notesMatch = notesHeader.matchEntire(line)
            if (notesMatch != null) {
                section = Section.NOTES
                sawSectionHeaders = true
                notesMatch.groupValues[2].trim().takeIf { it.isNotEmpty() }?.let { notes += it }
                continue
            }

            // Servings / time can appear anywhere, often on one line: "Serves 4 | Prep 10 min".
            if (section != Section.STEPS && section != Section.NOTES) {
                var consumed = false
                if (servings.isEmpty()) servingsRe.find(line)?.let { servings = cleanValue(it.groupValues[2]); consumed = true }
                if (time.isEmpty()) timeRe.find(line)?.let { time = cleanValue(it.groupValues[4]); consumed = true }
                if (consumed && line.length < 60) continue
            }

            when (section) {
                Section.HEADER -> header += line
                Section.INGREDIENTS -> ingredients += line
                Section.STEPS -> steps += line
                Section.NOTES -> notes += line
            }
        }

        // Title: the first header line that reads like a name, not an ingredient or a sentence.
        val titleLine = header.firstOrNull { looksLikeTitle(it) } ?: header.firstOrNull()
        if (titleLine != null) {
            title = titleLine
            header.remove(titleLine)
        }

        if (!sawSectionHeaders) {
            // No headings at all: sort every line by how it reads.
            classifyLoose(header, ingredients, steps)
        } else {
            // Leftover header text (an intro paragraph) becomes a note; short scraps (a byline) are dropped.
            val intro = joinParagraphs(header).split("\n").filter { it.length > 25 }
            notes.addAll(0, intro)
        }

        return Recipe(
            title = title.ifBlank { "Scanned recipe" }.let(::titleCase).take(80),
            servings = servings,
            time = time,
            ingredients = mergeIngredientLines(ingredients),
            steps = mergeStepLines(steps),
            notes = joinParagraphs(notes),
        )
    }

    // ---------- Helpers ----------

    /** Page furniture that shows up in scans and screenshots. */
    private fun isJunk(line: String): Boolean {
        val l = line.lowercase()
        if (line.length <= 1) return true
        if (Regex("""^(page )?\d+( of \d+)?$""").matches(l)) return true
        if (Regex("""^https?://|www\.|\.com\b""").containsMatchIn(l) && line.split(" ").size <= 3) return true
        if (l in setOf("print", "pin", "save", "share", "jump to recipe", "print recipe", "rate this recipe", "advertisement", "ad")) return true
        return false
    }

    private fun looksLikeTitle(line: String): Boolean =
        line.length in 3..60 &&
            !startsWithQuantity.containsMatchIn(line) &&
            !line.endsWith(".") &&
            !cookingVerbs.containsMatchIn(line) &&
            line.split(" ").size <= 9 &&
            !servingsRe.containsMatchIn(line) &&
            !timeRe.containsMatchIn(line)

    private fun looksLikeIngredient(line: String): Boolean {
        val clean = line.replace(bullet, "")
        return clean.length <= 70 && (startsWithQuantity.containsMatchIn(clean) || (hasUnit.containsMatchIn(clean) && clean.split(" ").size <= 8)) &&
            !cookingVerbs.containsMatchIn(clean)
    }

    private fun classifyLoose(header: MutableList<String>, ingredients: MutableList<String>, steps: MutableList<String>) {
        var inSteps = false
        for (line in header) {
            when {
                stepNumber.containsMatchIn(line) -> { inSteps = true; steps += line }
                !inSteps && looksLikeIngredient(line) -> ingredients += line
                cookingVerbs.containsMatchIn(line) || line.length > 45 -> { inSteps = true; steps += line }
                inSteps -> steps += line
                // Short, unclassified lines before the method are most likely ingredients ("salt and pepper").
                else -> ingredients += line
            }
        }
        header.clear()
    }

    /** Words an ingredient line doesn't end on unless it was cut off ("1 ½ cups all-purpose" / "flour"). */
    private val danglingEnd = Regex("""(-|,|\b(of|and|or|with|for|to|plus|about|at|into|room|finely|freshly|thinly|roughly|lightly|packed|all-purpose|extra-virgin|unsalted|sifted|self-rising|whole))$""", RegexOption.IGNORE_CASE)

    /** Ingredients rarely wrap; when they do, the line above stops mid-phrase and the rest has no quantity. */
    private fun mergeIngredientLines(lines: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (raw in lines) {
            val line = raw.replace(bullet, "").trim()
            if (line.isEmpty()) continue
            val continuation = out.isNotEmpty() && line.first().isLowerCase() && !startsWithQuantity.containsMatchIn(line) &&
                !bullet.containsMatchIn(raw) && line.split(" ").size <= 4 && danglingEnd.containsMatchIn(out.last())
            if (continuation) out[out.size - 1] = out.last() + " " + line else out += line
        }
        return out
    }

    /** Joins lines the scanner broke mid-sentence, and splits on step numbers. */
    private fun mergeStepLines(lines: List<String>): List<String> {
        val out = mutableListOf<String>()
        val numbered = lines.count { stepNumber.containsMatchIn(it) } >= 2
        for (raw in lines) {
            val isNewNumbered = stepNumber.containsMatchIn(raw)
            val line = raw.replace(stepNumber, "").replace(bullet, "").trim()
            if (line.isEmpty()) continue
            val startsNew = when {
                out.isEmpty() -> true
                numbered -> isNewNumbered || bullet.containsMatchIn(raw)
                else -> out.last().endsWithSentence() || bullet.containsMatchIn(raw)
            }
            if (startsNew) out += line else out[out.size - 1] = out.last() + " " + line
        }
        return out
    }

    private fun joinParagraphs(lines: List<String>): String {
        val out = StringBuilder()
        for (l in lines) {
            if (out.isNotEmpty()) out.append(if (out.endsWithSentence()) "\n" else " ")
            out.append(l.replace(bullet, ""))
        }
        return out.toString().trim()
    }

    private fun CharSequence.endsWithSentence() = isNotEmpty() && last() in ".!?:)"

    private fun cleanValue(s: String): String =
        s.trim().trimEnd('.', ',', ';', '|').replace(Regex("""\s*\b(prep|cook|total|serves|servings?)\b.*$""", RegexOption.IGNORE_CASE), "").trim()

    /** "CHOCOLATE CHIP COOKIES" → "Chocolate Chip Cookies"; normal titles are left alone. */
    private fun titleCase(s: String): String {
        val letters = s.filter { it.isLetter() }
        if (letters.isEmpty() || letters.any { it.isLowerCase() }) return s
        val small = setOf("a", "an", "and", "the", "of", "with", "in", "on", "for", "or", "to")
        return s.lowercase().split(" ").mapIndexed { i, w ->
            if (i > 0 && w in small) w else w.replaceFirstChar { it.uppercase() }
        }.joinToString(" ")
    }
}
