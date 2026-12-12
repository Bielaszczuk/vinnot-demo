package com.vinnot.marketing.domain.service;

import com.vinnot.marketing.domain.model.PostCopy;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Finds where a caption repeats what the images already say (#556): the caption must go deeper than the slides, never copy
 * them. Words are compared normalised (case, accents and punctuation ignored). A sentence of a slide body, of the hook or
 * of the call to action counts as repeated when the caption holds it whole (sentences of four or five words) or holds six
 * of its words in a row (longer sentences). Shorter sentences and slide titles are topic words a deeper text may share.
 * Dependency-free.
 */
public final class CaptionRepetition {
    static final int MIN_SENTENCE_WORDS = 4;
    static final int SHARED_RUN_WORDS = 6;
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?¡¿;:\\n]+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

    private CaptionRepetition() {
    }

    /**
     * What the caption of {@code copy} repeats ("the hook", "slide N", "the call to action"), or empty when it only goes
     * deeper. The legal line is never compared.
     */
    public static Optional<String> find(PostCopy copy) {
        String caption = " " + String.join(" ", words(copy.captionWithoutLegalLine())) + " ";
        if (repeats(caption, copy.hook())) {
            return Optional.of("the hook");
        }
        for (int index = 0; index < copy.slides().size(); index++) {
            if (repeats(caption, copy.slides().get(index).body())) {
                return Optional.of("slide " + (index + 1));
            }
        }
        return repeats(caption, copy.cta()) ? Optional.of("the call to action") : Optional.empty();
    }

    private static boolean repeats(String caption, String drawn) {
        for (String sentence : SENTENCE_END.split(drawn)) {
            List<String> words = words(sentence);
            if (words.size() < MIN_SENTENCE_WORDS) {
                continue;
            }
            int run = Math.min(words.size(), SHARED_RUN_WORDS);
            for (int start = 0; start + run <= words.size(); start++) {
                if (caption.contains(" " + String.join(" ", words.subList(start, start + run)) + " ")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<String> words(String text) {
        String plain = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
        return Arrays.stream(NOT_WORD.split(plain)).filter(word -> !word.isEmpty()).toList();
    }
}
