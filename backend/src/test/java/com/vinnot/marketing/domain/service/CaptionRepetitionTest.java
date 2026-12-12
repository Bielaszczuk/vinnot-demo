package com.vinnot.marketing.domain.service;

import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #556 S59c: the caption goes deeper than the slides and never repeats them. The check compares normalised words (case,
 * accents and punctuation ignored) and finds a slide sentence, the hook or the call to action copied into the caption.
 */
class CaptionRepetitionTest {
    static final List<String> TAGS = List.of("#vinnot", "#terroir", "#vino", "#suelo", "#clima");
    static final List<PostCopy.Slide> SLIDES = List.of(
            new PostCopy.Slide("El terroir", "Es todo lo que rodea a la vid: suelo, clima, relieve y la mano del hombre."),
            new PostCopy.Slide("El suelo", "Un suelo de piedra guarda el calor del día y lo devuelve a la uva de noche."),
            new PostCopy.Slide("El clima", "Con más frío la uva madura lento y conserva su acidez. Burdeos."));
    static final String HOOK = "¿Qué es el terroir?";
    static final String CTA = "¿Qué vino te hizo sentir un lugar?";

    private static PostCopy copy(String caption) {
        return PostCopy.of(PostLanguage.ES, HOOK, SLIDES, caption, TAGS, "Viñedo en una ladera", CTA);
    }

    @Test
    void aCaptionThatDeepensTheSameTopicPasses() {
        PostCopy deeper = copy("La caliza retiene agua y da vinos tensos; el granito se calienta rápido y da vinos más "
                + "maduros. Por eso dos parcelas vecinas pueden dar vinos distintos con la misma uva. ¿Lo notaste alguna vez?");

        assertThat(CaptionRepetition.find(deeper)).isEmpty();
    }

    @Test
    void aSlideSentenceCopiedIntoTheCaptionIsFoundIgnoringCaseAccentsAndPunctuation() {
        PostCopy repeated = copy("Para empezar: UN SUELO DE PIEDRA GUARDA EL CALOR DEL DIA, y lo devuelve a la uva de noche! Además...");

        assertThat(CaptionRepetition.find(repeated)).contains("slide 2");
    }

    @Test
    void aLongRunOfASlideSentenceCountsAsARepetitionAndAShortSharedPhraseDoesNot() {
        assertThat(CaptionRepetition.find(copy("Ojo: con más frío la uva madura lento, por eso los blancos del norte "
                + "son tan frescos."))).as("six words in a row from slide 3").contains("slide 3");
        assertThat(CaptionRepetition.find(copy("El suelo, el clima y la mano del hombre explican por qué cada lugar "
                + "sabe distinto."))).as("topic words and a short shared phrase").isEmpty();
    }

    @Test
    void aShortSlideSentenceIsNotARepetition() {
        assertThat(CaptionRepetition.find(copy("Burdeos es el ejemplo clásico de clima templado y oceánico."))).isEmpty();
    }

    @Test
    void theHookAndTheCallToActionAreNotRepeatedEither() {
        assertThat(CaptionRepetition.find(copy("¿Qué es el terroir? Te lo contamos en detalle aquí."))).contains("the hook");
        assertThat(CaptionRepetition.find(copy("Cada suelo cuenta algo. ¿Qué vino te hizo sentir un lugar?")))
                .contains("the call to action");
    }

    @Test
    void theLegalLineIsNotPartOfTheComparison() {
        PostCopy deeper = copy("La caliza retiene agua y da vinos tensos y largos.");

        assertThat(deeper.caption()).endsWith(PostLanguage.ES.legalLine());
        assertThat(CaptionRepetition.find(deeper)).isEmpty();
    }
}
