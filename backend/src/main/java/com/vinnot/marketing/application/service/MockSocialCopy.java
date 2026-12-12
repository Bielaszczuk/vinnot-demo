package com.vinnot.marketing.application.service;

import com.vinnot.marketing.domain.model.ContentPillar;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopies;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import com.vinnot.marketing.domain.model.WineDay;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * The deterministic copy of mock mode (#489): valid, recognisable as simulated, the same for the same post, and written in
 * neutral Spanish ("tú") and in English without regional terms (#497), with one slide of each design (#556).
 */
@Service
public class MockSocialCopy {
    private static final List<String> HASHTAGS_ES = List.of("#vinnot", "#vino", "#cata", "#enologia", "#copa");
    private static final int MOCK_BODY = 3;
    private static final int MOCK_ACIDITY = 4;
    private static final List<String> HASHTAGS_EN = List.of("#vinnot", "#wine", "#winetasting", "#oenology", "#winelover");

    public PostCopies write(ContentPillar pillar, WineDay wineDay, LocalDate date) {
        boolean feature = ContentPillar.APP_FEATURE.equals(pillar.code());
        String illustration = "a simulated still life for " + (Objects.isNull(wineDay) ? pillar.nameEn() : wineDay.nameEn())
                + ": a wine glass and a bunch of grapes";
        String topicEs = Objects.isNull(wineDay) ? pillar.nameEs() : wineDay.nameEs();
        PostCopy es = PostCopy.of(PostLanguage.ES,
                Objects.isNull(wineDay) ? pillar.nameEs() + " de la semana" : "Hoy es el " + wineDay.nameEs(),
                slides("Copia simulada", "Pilar: " + pillar.nameEs() + ".", "Tema", topicEs + ".", "Fecha", "Se publica el " + date + ".",
                        "Cuerpo", "Acidez"),
                "Copia simulada de Vinnot para " + topicEs + " (" + pillar.nameEs() + "), programada para el " + date + ".", HASHTAGS_ES,
                "Ilustración de una copa de vino sobre fondo color vino",
                feature ? "Regístrate en vinnot.com/share y guarda tu primer vino. ¿Cuál sería?"
                        : "¿Qué vino abrirías hoy? Cuéntanos en los comentarios.", illustration);
        String topicEn = Objects.isNull(wineDay) ? pillar.nameEn() : wineDay.nameEn();
        PostCopy en = PostCopy.of(PostLanguage.EN,
                Objects.isNull(wineDay) ? pillar.nameEn() + " of the week" : "Today is " + wineDay.nameEn(),
                slides("Simulated copy", "Pillar: " + pillar.nameEn() + ".", "Topic", topicEn + ".", "Date", "Published on " + date + ".",
                        "Body", "Acidity"),
                "Simulated Vinnot copy for " + topicEn + " (" + pillar.nameEn() + "), scheduled for " + date + ".", HASHTAGS_EN,
                "Illustration of a wine glass on a burgundy background",
                feature ? "Sign up at vinnot.com/share and save your first wine. Which one would it be?"
                        : "Which wine would you open today? Tell us in the comments.", illustration);
        return new PostCopies(es, en);
    }

    /** One slide of each layout (#556), so mock mode shows every design: a spot, a dots chart and a versus pair. */
    private static List<PostCopy.Slide> slides(String firstTitle, String firstBody, String secondTitle, String secondBody, String thirdTitle,
            String thirdBody, String body, String acidity) {
        return List.of(new PostCopy.Slide(firstTitle, firstBody, SlideLayout.SPOT, SpotKey.GLASS_RED, null, null),
                new PostCopy.Slide(secondTitle, secondBody, SlideLayout.CHART, SpotKey.GRAPE_MERLOT, null, new MiniChart(MiniChart.Kind.DOTS,
                        null, null, List.of(new MiniChart.Row(body, MOCK_BODY), new MiniChart.Row(acidity, MOCK_ACIDITY)))),
                new PostCopy.Slide(thirdTitle, thirdBody, SlideLayout.VERSUS, SpotKey.GRAPE_MERLOT, SpotKey.GRAPE_CABERNET_SAUVIGNON, null));
    }
}
