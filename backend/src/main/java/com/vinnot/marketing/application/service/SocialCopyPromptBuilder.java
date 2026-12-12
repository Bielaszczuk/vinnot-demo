package com.vinnot.marketing.application.service;

import com.vinnot.marketing.domain.model.CarouselFormat;
import com.vinnot.marketing.domain.model.ContentPillar;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopies;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SpotKey;
import com.vinnot.marketing.domain.model.WineDay;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * The prompts of the copy generation (#489, #497). One completion writes the post in neutral Spanish and in English, so
 * both state the same facts; the instructions are in English: the Vinnot voice, what each post must carry, how pairings
 * are written, the pillar's brief, the wine day when there is one, and the JSON contract with the limits {@link PostCopy}
 * enforces. The legal lines are never requested: the domain appends them. The fact check reads both languages at once. A
 * rewrite repeats the copy prompt with the reason the previous answer was rejected (#501), and a regeneration after a
 * failed fact check repeats it with every issue the check found. Posts answer one everyday question in plain words, one idea
 * per slide, with every technical term defined on its own slide and no institutional filler, and the caption goes deeper
 * than the slides instead of repeating them (#556). Each slide is a headline of a few words with a caption strip, a spot
 * illustration from the {@link SpotKey} catalog and, when it helps, a {@link MiniChart}; the fact check reads the chart
 * values too. Each post follows one {@link CarouselFormat} with its slide count and sequence.
 */
@Service
public class SocialCopyPromptBuilder {
    static final String VOICE = "Voice: a knowledgeable, warm sommelier talking to people around the world who enjoy wine but are "
            + "not experts: refined, clear and close, never snobbish and never coarse. Plain words come first; a technical term "
            + "(malolactic fermentation, lees ageing, tannin, terroir) appears only when it helps, and it is explained in a few words "
            + "a beginner understands.";
    static final String LANGUAGES = "Write the post twice, with the same facts: \"es\" in neutral Spanish that reads naturally in any "
            + "Spanish-speaking country, addressing the reader as \"tú\" (no voseo, no regional slang, no local idioms), and \"en\" in "
            + "natural, idiomatic English for an international audience (an adaptation, not a word-for-word translation).";
    static final String FRAMING = "Vinnot is a global app to discover, save and compare wines; it is not described as Argentine. Do "
            + "not frame the post around Argentina or any single country unless the topic itself comes from there (for example the "
            + "origin of Malbec World Day, or Torrontés). Do not state a publishing time, a time of day or a local time zone.";
    static final String SUBSTANCE = "Substance: every post carries concrete, verifiable facts that change how the reader tastes, "
            + "chooses or enjoys wine: grape and style traits (body, acidity, tannin, aromatics) and why they taste that way, main "
            + "regions around the world and what the place does to the wine, winemaking choices and how they show in the glass, "
            + "origin and history when they explain the glass, ageing potential. No filler, and no jokes at the expense of wine "
            + "culture. Only facts you are sure of: if you are not certain of a number, a date or an origin, leave it out.";
    static final String DEPTH = "Clarity: write for people who enjoy wine and want to understand it, not for experts. Each post "
            + "answers one question a normal person would ask (for example \"why is this wine smoother?\", \"what is terroir?\", "
            + "\"how can a wine smell of plum?\") and builds the answer with one idea per slide, in plain words, each slide with a "
            + "concrete fact, a comparison or an everyday image. Every technical term is defined on the same slide where it "
            + "appears, in plain words: never assume the reader already knows it. Leave out institutional filler: who created or "
            + "promotes a day, associations, councils, founding dates and lists of producer names do not interest readers. Never "
            + "use clichés or empty phrases such as \"el vino es cultura\", \"ideal para compartir\", \"perfecto para cualquier "
            + "ocasión\" or \"wine brings people together\", and leave out local folklore and street food: a country's wines, "
            + "grapes, days and history are welcome, its local dishes and customs are not the subject.";
    static final String PAIRINGS = "Pairings: only by food category, with refined examples, explained by structure (fat, acidity, "
            + "tannin, salt). In Spanish name them like \"quesos de pasta dura y madurados (parmesano, pecorino)\", \"quesos semiduros "
            + "de tenor graso medio (fontina, gruyère)\", \"carnes rojas\", \"carnes blancas\", \"pescados grasos\", \"hongos y verduras "
            + "asadas\"; in English like \"hard aged cheeses (Parmesan, Pecorino)\", \"semi-hard cheeses of medium fat (Fontina, "
            + "Gruyère)\", \"red meat\", \"white meat\", \"oily fish\", \"mushrooms and roasted vegetables\". Never street food or fast "
            + "food (pizza, empanadas, choripán, hamburguesas, alfajores, helado) and never a single home dish.";
    static final String CAPTION = "Caption: it never repeats a sentence of the slides, the hook or the \"cta\": readers already "
            + "saw them on the images. It goes one step deeper into the same topic with what the slides had no room for: the why "
            + "behind a slide, an example, a nuance or a practical tip, in two to four short paragraphs, and it ends with its own "
            + "short question for the comments, worded differently from the \"cta\".";
    static final String SLIDES = "Slides: each content slide is one idea, drawn like a hand-made card: a headline of 2 to 5 big "
            + "words in \"title\" (\"El suelo\", \"Merlot vs Cabernet\") and, in \"body\", a caption strip that continues or "
            + "explains it in one or two short sentences. Give it the \"spot\" illustration from the list that shows its idea (a "
            + "soil, a grape, a glass, an aroma, a food category), or null when none fits. Layout \"chart\" adds a small chart: "
            + "\"dots\" for a profile (body, tannin, acidity), \"bars\" for amounts (how much water or heat a soil keeps), "
            + "\"scale\" for markers between two ends (light to full body, cold to warm climate). Layout \"versus\" compares two "
            + "things side by side (Merlot vs Cabernet, myth vs reality), with the second one's spot in \"versusSpot\" and, in a "
            + "chart, both values on every row. Use only values you are sure of; otherwise use layout \"spot\" without a chart.";
    static final String LIMITS = "Every character limit below is a hard limit, counted in characters with spaces, in each "
            + "language: an answer with one field over its limit is discarded. Spanish runs longer than English, so keep each "
            + "slide body to one or two short sentences (at most 22 words) and check the Spanish fields first. The closing "
            + "question or call goes in \"cta\", which is drawn on the last slide, and every COPY has every field.";
    static final Map<CarouselFormat, String> FORMATS = formats();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);

    public String copyPrompt(ContentPillar pillar, WineDay wineDay, LocalDate date) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("You write the Instagram and TikTok carousel posts of Vinnot.\n")
                .append(VOICE).append('\n').append(LANGUAGES).append('\n').append(FRAMING).append('\n')
                .append(SUBSTANCE).append('\n').append(DEPTH).append('\n').append(PAIRINGS).append('\n').append(CAPTION).append('\n').append(SLIDES).append("\n\n")
                .append("The post goes out on ").append(DAY.format(date)).append(".\n")
                .append("Content pillar: ").append(pillar.nameEn()).append(" (").append(pillar.nameEs()).append(").\n")
                .append(pillar.briefEn()).append('\n');
        if (Objects.nonNull(wineDay)) {
            prompt.append("That day is ").append(wineDay.nameEn()).append(" (in Spanish: ").append(wineDay.nameEs()).append(")");
            if (Objects.nonNull(wineDay.countryCode())) {
                prompt.append(", from ").append(wineDay.countryCode());
            }
            prompt.append(": the day is only the hook. The post is about the grape or style itself (how it tastes and why, where it ")
                    .append("grows, which foods it suits), not about the day, who promotes it or since when.\n");
        }
        prompt.append("\nPick the one carousel format that best answers the post's question and follow its count of content slides ")
                .append("and its sequence (the cover with the hook and the closing card with the \"cta\" come on top):\n");
        for (CarouselFormat format : CarouselFormat.values()) {
            prompt.append("- \"").append(format.code()).append("\": ").append(FORMATS.get(format)).append("; ").append(format.minSlides())
                    .append(" to ").append(format.maxSlides()).append(" slides; ").append(format.sequence()).append(".\n");
        }
        if (ContentPillar.APP_FEATURE.equals(pillar.code())) {
            prompt.append("Show the app feature as the answer to a real need; the \"cta\" is a call to sign up at vinnot.com/share.\n");
        } else {
            prompt.append("Do not mention the app or any link; the \"cta\" is a question readers can answer in the comments.\n");
        }
        prompt.append("Do not include any legal notice about drinking alcohol: we add it ourselves.\n")
                .append(LIMITS).append("\n\n")
                .append("Reply with valid JSON only, no text around it, in exactly this shape:\n")
                .append("{\n")
                .append("  \"es\": COPY,  // the post in neutral Spanish\n")
                .append("  \"en\": COPY,  // the same post in English\n")
                .append("  \"format\": \"the code of the carousel format, the same for both languages\",\n")
                .append("  \"illustration\": \"in English, up to ").append(PostCopy.ILLUSTRATION_MAX)
                .append(" characters: the visual subject of the cover illustration (an object or a wine scene), with no text ")
                .append("and no people\"\n")
                .append("}\n")
                .append("where each COPY is:\n")
                .append("{\n")
                .append("  \"hook\": \"first line of the cover, up to ").append(PostCopy.HOOK_MAX).append(" characters\",\n")
                .append("  \"cta\": \"required in both languages, never empty, up to ").append(PostCopy.CTA_MAX)
                .append(" characters: the closing question for the comments (for the app feature, the call to sign up)\",\n")
                .append("  \"slides\": [SLIDE],  // ").append(PostCopy.SLIDES_MIN).append(" to ").append(PostCopy.SLIDES_MAX)
                .append(" slides\n")
                .append("  \"caption\": \"up to ").append(PostCopy.CAPTION_MAX).append(" characters: goes deeper than the slides ")
                .append("without repeating any of their sentences, the hook or the cta, and ends with its own question\",\n")
                .append("  \"hashtags\": [\"#vinnot\", \"...\"],  // ").append(PostCopy.HASHTAGS_MIN).append(" to ")
                .append(PostCopy.HASHTAGS_MAX).append(", always with #vinnot; Spanish and English hashtags may differ\n")
                .append("  \"altText\": \"image description for accessibility, up to ").append(PostCopy.ALT_TEXT_MAX)
                .append(" characters\"\n")
                .append("}\n")
                .append("where each SLIDE is:\n")
                .append("{\n")
                .append("  \"layout\": \"spot\", \"chart\" or \"versus\",\n")
                .append("  \"title\": \"the headline, 2 to 5 words, up to ").append(PostCopy.SLIDE_TITLE_MAX).append(" characters\",\n")
                .append("  \"body\": \"the caption strip, up to ").append(PostCopy.SLIDE_BODY_MAX).append(" characters, at most 22 words\",\n")
                .append("  \"spot\": a SPOT code or null,\n")
                .append("  \"versusSpot\": only for \"versus\", the second side's SPOT code or null,\n")
                .append("  \"chart\": CHART, required for \"chart\", optional for \"versus\", null for \"spot\"\n")
                .append("}\n")
                .append("CHART is {\"kind\": \"dots\", \"bars\" or \"scale\", \"from\": \"left end, required for scale\", \"to\": ")
                .append("\"right end, required for scale\", \"rows\": [{\"label\": \"...\", \"value\": ").append(MiniChart.VALUE_MIN)
                .append(" to ").append(MiniChart.VALUE_MAX).append(", \"versus\": the second side's value, only for \"versus\"}]}, with ")
                .append(MiniChart.ROWS_MIN).append(" to ").append(MiniChart.ROWS_MAX).append(" rows and every label and scale end up to ")
                .append(MiniChart.LABEL_MAX).append(" characters.\n")
                .append("SPOT codes: ").append(Arrays.stream(SpotKey.values()).map(SpotKey::code).collect(Collectors.joining(", ")))
                .append(".\n");
        return prompt.toString();
    }

    private static Map<CarouselFormat, String> formats() {
        Map<CarouselFormat, String> formats = new EnumMap<>(CarouselFormat.class);
        formats.put(CarouselFormat.CONCEPT, "a concept split into its parts (terroir = soil + climate + relief + the people who work it), "
                + "also a wine term explained in plain words");
        formats.put(CarouselFormat.SCALE, "a scale between two ends (light to full body, cold to warm climate) with wines or places on it");
        formats.put(CarouselFormat.VERSUS, "two things side by side (Merlot vs Cabernet, the same grape in two places)");
        formats.put(CarouselFormat.REGION_MAP, "a region on the map and what each part of it gives the wine");
        formats.put(CarouselFormat.STEPS, "a process step by step (how a red wine is made)");
        formats.put(CarouselFormat.LABEL, "how to read a wine label, part by part");
        formats.put(CarouselFormat.MYTH_REALITY, "myths and what is true instead");
        formats.put(CarouselFormat.TRIVIA, "trivia: a question with options A, B, C and D, or a few questions, answered on the last slide");
        formats.put(CarouselFormat.PAIRING, "pairing by food category, explained by structure");
        formats.put(CarouselFormat.FACTS, "\"N facts about X\"");
        return Collections.unmodifiableMap(formats);
    }

    /** The copy prompt again, with the reason the previous answer was rejected. */
    public String rewritePrompt(String copyPrompt, String rejection) {
        return copyPrompt + "\nYour previous answer was rejected: " + rejection + ". Write the whole answer again, in the same "
                + "JSON shape, with every field within its limit.\n";
    }

    /** The copy prompt again, with every problem the fact check found in the previous answer, so the rewrite fixes them. */
    public String factCorrectionPrompt(String copyPrompt, List<String> issues) {
        StringBuilder prompt = new StringBuilder(copyPrompt)
                .append("\nThe fact check of your previous answer found these problems:\n");
        issues.forEach(issue -> prompt.append("- ").append(issue).append('\n'));
        return prompt.append("Fix every one of them and keep only facts you are sure of. Write the whole answer again in the ")
                .append("same JSON shape, with every field within its limit.\n").toString();
    }

    public String factCheckPrompt(PostCopies copies) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Fact-check this wine post, written in Spanish and in English. Flag only a factual claim that is clearly false ")
                .append("or invented (dates, numbers, origins, grapes, regions, winemaking), or a fact one language states and the ")
                .append("other contradicts; tone and opinions do not count.\n");
        for (PostLanguage language : copies.languages()) {
            PostCopy copy = copies.get(language);
            prompt.append("\n[").append(language.code()).append("]\nHook: ").append(copy.hook()).append('\n');
            for (PostCopy.Slide slide : copy.slides()) {
                prompt.append("Slide: ").append(slide.title()).append(" — ").append(slide.body());
                chart(prompt, slide.chart());
                prompt.append('\n');
            }
            prompt.append("Caption: ").append(copy.captionWithoutLegalLine()).append('\n');
        }
        prompt.append("\nReply with valid JSON only: {\"ok\": true or false, \"issues\": [\"each problem in one sentence, in Spanish\"]}.\n");
        return prompt.toString();
    }

    /** A slide's chart for the fact check: its values are claims too (#556). */
    private static void chart(StringBuilder prompt, MiniChart chart) {
        if (Objects.isNull(chart)) {
            return;
        }
        prompt.append(" [chart");
        if (Objects.nonNull(chart.from())) {
            prompt.append(" from ").append(chart.from()).append(" to ").append(chart.to());
        }
        prompt.append(": ").append(chart.rows().stream().map(row -> row.label() + " " + row.value() + "/" + MiniChart.VALUE_MAX
                + (Objects.isNull(row.versus()) ? "" : " vs " + row.versus() + "/" + MiniChart.VALUE_MAX)).collect(Collectors.joining(", ")))
                .append(']');
    }
}
