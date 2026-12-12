package com.vinnot.marketing.infrastructure.render;

import com.vinnot.marketing.domain.model.SpotKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** #556 S59f: the bundled spot library holds exactly one transparent, small watercolor spot per catalog key. */
class SpotLibraryTest {
    private static final int MAX_SIDE = 1254;
    private static final long MAX_FILE_BYTES = 300 * 1024;

    @Test
    void everyCatalogKeyHasAFileAndEveryFileHasACatalogKey() throws IOException, URISyntaxException {
        URL folder = SpotLibraryTest.class.getClassLoader().getResource(RenderAssets.SPOT_FOLDER);
        assertThat(folder).as("the spot library folder is bundled").isNotNull();
        Set<String> files;
        try (Stream<Path> listed = Files.list(Path.of(folder.toURI()))) {
            files = listed.map(path -> path.getFileName().toString()).collect(Collectors.toSet());
        }
        Set<String> expected = Arrays.stream(SpotKey.values()).map(spot -> spot.code() + RenderAssets.SPOT_EXTENSION)
                .collect(Collectors.toSet());

        assertThat(files).as("files without a catalog key").isSubsetOf(expected);
        assertThat(expected).as("catalog keys without a file").isSubsetOf(files);
    }

    @ParameterizedTest
    @EnumSource(SpotKey.class)
    void everySpotDecodesAsOneTransparentSubjectWithinTheSizeBudget(SpotKey spot) throws IOException, URISyntaxException {
        URL file = SpotLibraryTest.class.getClassLoader().getResource(RenderAssets.spotPath(spot));
        assertThat(file).as(spot.code()).isNotNull();
        assertThat(Files.size(Path.of(file.toURI()))).as("%s stays small", spot.code()).isLessThanOrEqualTo(MAX_FILE_BYTES);

        BufferedImage image = new RenderAssets().spot(spot).orElseThrow();

        assertThat(image.getColorModel().hasAlpha()).isTrue();
        assertThat(Math.max(image.getWidth(), image.getHeight())).isLessThanOrEqualTo(MAX_SIDE);
        int right = image.getWidth() - 1;
        int bottom = image.getHeight() - 1;
        assertThat(List.of(image.getRGB(0, 0), image.getRGB(right, 0), image.getRGB(0, bottom), image.getRGB(right, bottom)))
                .as("%s has a transparent background", spot.code()).allMatch(argb -> argb >>> 24 == 0);
        assertThat(opaqueShare(image)).as("%s has a subject", spot.code()).isGreaterThan(0.05);
    }

    private static double opaqueShare(BufferedImage image) {
        int opaque = 0;
        int sampled = 0;
        for (int y = 0; y < image.getHeight(); y += 8) {
            for (int x = 0; x < image.getWidth(); x += 8) {
                sampled++;
                if (image.getRGB(x, y) >>> 24 > 128) {
                    opaque++;
                }
            }
        }
        return (double) opaque / sampled;
    }
}
