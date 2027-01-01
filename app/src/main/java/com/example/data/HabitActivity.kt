package com.example.data

/**
 * What a habit is about, worked out from its category and name.
 * Decides which fox reacts when the habit is completed.
 */
enum class HabitActivity {
    WATER, GYM, MEDITATION, READING, RUNNING, SLEEP, STUDY, OTHER;

    companion object {
        private val keywords: Map<String, HabitActivity> = buildMap {
            fun add(activity: HabitActivity, vararg words: String) = words.forEach { put(it, activity) }
            add(WATER, "water", "hydrate", "hydrated", "hydration")
            add(
                GYM, "gym", "workout", "workouts", "exercise", "exercises", "lift", "lifting", "weights",
                "weightlifting", "strength", "squat", "squats", "pushup", "pushups", "pullup", "pullups",
                "plank", "planks", "crossfit", "dumbbell", "dumbbells", "cardio"
            )
            add(
                MEDITATION, "meditate", "meditating", "meditation", "mindful", "mindfulness", "breathe",
                "breathing", "breathwork", "yoga", "zen"
            )
            add(READING, "read", "reading", "books", "novel", "pages", "chapter", "kindle")
            add(RUNNING, "run", "running", "jog", "jogging", "walk", "walking", "steps", "treadmill", "marathon")
            add(SLEEP, "sleep", "sleeping", "asleep", "nap", "bedtime")
            add(
                STUDY, "study", "studying", "learn", "learning", "code", "coding", "programming", "homework",
                "revise", "revision", "review", "exam", "lecture", "work"
            )
        }

        /** The category a new habit gets, so that nobody has to choose one. */
        fun categoryFor(name: String): String = when (match(name)) {
            WATER, SLEEP -> "Health"
            GYM, RUNNING -> "Fitness"
            MEDITATION -> "Mindfulness"
            READING, STUDY -> "Productivity"
            OTHER, null -> "General"
        }

        private val builtInCategories = setOf("health", "fitness", "mindfulness", "productivity", "general")

        // "Water the plants" is not a drink
        private val gardening = setOf("plant", "plants", "garden", "flowers", "lawn")
        // "Drink 8 glasses" says nothing else, so it is about water
        private val glasses = setOf("glass", "glasses")
        private val otherDrinks = setOf("wine", "beer", "milk", "juice", "coffee", "tea", "soda", "smoothie")
        private val wordPattern = Regex("\\p{L}+")

        fun of(habit: Habit): HabitActivity {
            val builtIn = when (habit.category.trim().lowercase()) {
                "fitness" -> GYM
                "mindfulness" -> MEDITATION
                "productivity" -> STUDY
                else -> null
            }
            return named(habit) ?: builtIn ?: OTHER
        }

        /**
         * Only what the user wrote themselves: a category they typed ("Reading"), or else the name.
         * The built-in categories are a rough guess, so they do not count here.
         */
        fun named(habit: Habit): HabitActivity? {
            val isBuiltIn = habit.category.trim().lowercase() in builtInCategories
            return (if (isBuiltIn) null else match(habit.category)) ?: match(habit.name)
        }

        /** The first word that says something wins: "Read before sleep" is about reading. */
        private fun match(text: String): HabitActivity? {
            val joined = text.lowercase()
                .replace(Regex("\\b(work|push|pull)[ -](out|outs|up|ups)\\b"), "$1$2")
            val words = wordPattern.findAll(joined).map { it.value }.toList()
            val isGardening = words.any { it in gardening }
            return words.firstNotNullOfOrNull { word ->
                keywords[word]?.takeUnless { it == WATER && isGardening }
            } ?: WATER.takeIf { "drink" in words && words.any { it in glasses } && words.none { it in otherDrinks } }
        }
    }
}
