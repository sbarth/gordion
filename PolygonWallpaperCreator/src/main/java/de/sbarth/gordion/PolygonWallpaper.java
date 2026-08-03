package de.sbarth.gordion;

import java.awt.image.RenderedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javax.imageio.ImageIO;

public final class PolygonWallpaper {
    private static final int DEFAULT_WIDTH = 1920;
    private static final int DEFAULT_HEIGHT = 1080;
    private static final Color DEFAULT_GRADIENT_FROM = Color.web("#1f3c88");
    private static final Color DEFAULT_GRADIENT_TO = Color.web("#8fd3f4");
    private static final GradientDirection DEFAULT_GRADIENT_DIRECTION = GradientDirection.DIAGONAL;
    private static final long DEFAULT_SEED = 20260324L;
    private static final double DEFAULT_DETAIL_LEVEL = 1.0;
    private static final double TARGET_POLYGON_AREA = 18_000.0;
    private static final double MIN_CELL_SIZE = 12.0;
    private static final double MAX_CELL_SIZE = 140.0;
    private static final double DEFAULT_MESH_JITTER = 0.48;
    private static final int DEFAULT_COLOR_BANDS = 8;
    private static final double DEFAULT_FACE_COLOR_VARIANCE = 0.08;
    private static final StylePreset DEFAULT_STYLE_PRESET = StylePreset.BALANCED;

    private final int width;
    private final int height;
    private final Color gradientFrom;
    private final Color gradientTo;
    private final List<Color> gradientColors;
    private final GradientDirection gradientDirection;
    private final long seed;
    private final double detailLevel;
    private final double meshJitter;
    private final int colorBands;
    private final double faceColorVariance;

    private PolygonWallpaper(Builder builder) {
        this.width = builder.width;
        this.height = builder.height;
        this.gradientColors = List.copyOf(builder.gradientColors);
        this.gradientFrom = gradientColors.getFirst();
        this.gradientTo = gradientColors.getLast();
        this.gradientDirection = builder.gradientDirection;
        this.seed = builder.seed;
        this.detailLevel = builder.detailLevel;
        this.meshJitter = builder.meshJitter;
        this.colorBands = builder.colorBands;
        this.faceColorVariance = builder.faceColorVariance;
    }

    public static Builder builder() {
        return new Builder();
    }

    public WritableImage generate() {
        final var image = new WritableImage(width, height);
        final var pixelWriter = image.getPixelWriter();
        renderBackground(pixelWriter);
        renderPolygonMesh(pixelWriter);
        return image;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Color getGradientFrom() {
        return gradientFrom;
    }

    public Color getGradientTo() {
        return gradientTo;
    }

    public List<Color> getGradientColors() {
        return gradientColors;
    }

    public GradientDirection getGradientDirection() {
        return gradientDirection;
    }

    public long getSeed() {
        return seed;
    }

    public double getDetailLevel() {
        return detailLevel;
    }

    public double getMeshJitter() {
        return meshJitter;
    }

    public int getColorBands() {
        return colorBands;
    }

    public double getFaceColorVariance() {
        return faceColorVariance;
    }

    public Path savePng(Path targetPath) {
        Objects.requireNonNull(targetPath, "targetPath must not be null");

        final Path parent = targetPath.getParent();
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            final RenderedImage renderedImage = SwingFXUtils.fromFXImage(generate(), null);
            if (!ImageIO.write(renderedImage, "png", targetPath.toFile())) {
                throw new IllegalStateException("No PNG writer available for target " + targetPath);
            }
            return targetPath;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save wallpaper to " + targetPath, exception);
        }
    }

    private void renderBackground(PixelWriter pixelWriter) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixelWriter.setColor(x, y, colorAt(x + 0.5, y + 0.5));
            }
        }
    }

    private void renderPolygonMesh(PixelWriter pixelWriter) {
        final double baseCellSize = calculateBaseCellSize();
        final int columns = Math.max(2, (int) Math.ceil(width / baseCellSize) + 2);
        final int rows = Math.max(2, (int) Math.ceil(height / baseCellSize) + 2);
        final double cellWidth = width / (double) (columns - 1);
        final double cellHeight = height / (double) (rows - 1);
        final double jitterX = cellWidth * meshJitter;
        final double jitterY = cellHeight * meshJitter;
        final var random = new Random(seed);
        final var points = createMeshPoints(rows, columns, cellWidth, cellHeight, jitterX, jitterY, random);

        for (int row = 0; row < rows - 1; row++) {
            for (int column = 0; column < columns - 1; column++) {
                fillCell(pixelWriter, points, row, column, random.nextBoolean());
            }
        }
    }

    double calculateBaseCellSize() {
        final double effectivePolygonArea = TARGET_POLYGON_AREA / detailLevel;
        final double cellSize = Math.sqrt(Math.max(1.0, effectivePolygonArea));
        final double aspectAwareSize = cellSize * 0.92;
        return Math.clamp(aspectAwareSize, MIN_CELL_SIZE, MAX_CELL_SIZE);
    }

    int estimatePolygonCount() {
        final double cellSize = calculateBaseCellSize();
        final int columns = Math.max(2, (int) Math.ceil(width / cellSize) + 2);
        final int rows = Math.max(2, (int) Math.ceil(height / cellSize) + 2);
        return (columns - 1) * (rows - 1) * 2;
    }

    private Point[][] createMeshPoints(int rows, int columns, double cellWidth, double cellHeight, double jitterX, double jitterY, Random random) {
        final var points = new Point[rows][columns];

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                final boolean boundary = row == 0 || row == rows - 1 || column == 0 || column == columns - 1;
                final double baseX = clamp(column * cellWidth, width - 1.0);
                final double baseY = clamp(row * cellHeight, height - 1.0);
                final double x = boundary ? baseX : clamp(baseX + nextDouble(random, -jitterX, jitterX), width - 1.0);
                final double y = boundary ? baseY : clamp(baseY + nextDouble(random, -jitterY, jitterY), height - 1.0);
                points[row][column] = new Point(x, y);
            }
        }
        return points;
    }

    private void fillCell(PixelWriter pixelWriter, Point[][] points, int row, int column, boolean flipDiagonal) {
        final Point topLeft = points[row][column];
        final Point topRight = points[row][column + 1];
        final Point bottomLeft = points[row + 1][column];
        final Point bottomRight = points[row + 1][column + 1];

        if (flipDiagonal) {
            fillTriangle(pixelWriter, topLeft, topRight, bottomRight, row, column, 0);
            fillTriangle(pixelWriter, topLeft, bottomLeft, bottomRight, row, column, 1);
            return;
        }
        fillTriangle(pixelWriter, topLeft, topRight, bottomLeft, row, column, 0);
        fillTriangle(pixelWriter, topRight, bottomLeft, bottomRight, row, column, 1);
    }

    private void fillTriangle(PixelWriter pixelWriter, Point a, Point b, Point c, int row, int column, int triangleIndex) {
        final int minX = Math.max(0, (int) Math.floor(Math.min(a.x, Math.min(b.x, c.x))));
        final int maxX = Math.min(width - 1, (int) Math.ceil(Math.max(a.x, Math.max(b.x, c.x))));
        final int minY = Math.max(0, (int) Math.floor(Math.min(a.y, Math.min(b.y, c.y))));
        final int maxY = Math.min(height - 1, (int) Math.ceil(Math.max(a.y, Math.max(b.y, c.y))));
        final double denominator = edge(a, b, c);
        if (Math.abs(denominator) < 0.000001) {
            return;
        }

        final double centerX = (a.x + b.x + c.x) / 3.0;
        final double centerY = (a.y + b.y + c.y) / 3.0;
        final Color fillColor = colorAtFace(centerX, centerY, row, column, triangleIndex);

        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                final double sampleX = x + 0.5;
                final double sampleY = y + 0.5;
                final double w0 = edge(b, c, sampleX, sampleY);
                final double w1 = edge(c, a, sampleX, sampleY);
                final double w2 = edge(a, b, sampleX, sampleY);
                if (hasSameSign(denominator, w0) && hasSameSign(denominator, w1) && hasSameSign(denominator, w2)) {
                    pixelWriter.setColor(x, y, fillColor);
                }
            }
        }
    }

    private Color colorAtFace(double x, double y, int row, int column, int triangleIndex) {
        if (gradientColors.size() == 1) {
            return gradientColors.getFirst();
        }

        final double baseProgress = gradientDirection.progress(x, y, width, height);
        final double quantizedProgress = quantizeProgress(baseProgress);
        final double variedProgress = clamp(quantizedProgress + faceOffset(row, column, triangleIndex), 1.0);
        return colorAtProgress(variedProgress);
    }

    private double quantizeProgress(double progress) {
        if (colorBands <= 1) {
            return clamp(progress, 1.0);
        }
        final int steps = colorBands - 1;
        final double quantized = Math.round(clamp(progress, 1.0) * steps) / (double) steps;
        return clamp(quantized, 1.0);
    }

    private double faceOffset(int row, int column, int triangleIndex) {
        if (faceColorVariance <= 0.0) {
            return 0.0;
        }
        final long mixed = mix(seed, row, column, triangleIndex);
        final double normalized = (double) (mixed & ((1L << 53) - 1)) / (double) ((1L << 53) - 1);
        return (normalized * 2.0 - 1.0) * faceColorVariance;
    }

    private Color colorAtProgress(double progress) {
        final double scaled = clamp(progress, 1.0) * (gradientColors.size() - 1);
        final int lowerIndex = Math.min(gradientColors.size() - 2, (int) Math.floor(scaled));
        final int upperIndex = lowerIndex + 1;
        final double localProgress = scaled - lowerIndex;
        return gradientColors.get(lowerIndex).interpolate(gradientColors.get(upperIndex), localProgress);
    }

    private static long mix(long seed, int row, int column, int triangleIndex) {
        long value = seed;
        value ^= 0x9E3779B97F4A7C15L * (row + 1L);
        value ^= 0xC2B2AE3D27D4EB4FL * (column + 1L);
        value ^= 0x165667B19E3779F9L * (triangleIndex + 1L);
        value ^= (value >>> 30);
        value *= 0xBF58476D1CE4E5B9L;
        value ^= (value >>> 27);
        value *= 0x94D049BB133111EBL;
        value ^= (value >>> 31);
        return value;
    }

    private Color colorAt(double x, double y) {
        final double normalized = gradientDirection.progress(x, y, width, height);
        if (gradientColors.size() == 1) {
            return gradientColors.getFirst();
        }
        return colorAtProgress(normalized);
    }

    private static double nextDouble(Random random, double min, double max) {
        return min + (random.nextDouble() * (max - min));
    }

    private static boolean hasSameSign(double reference, double value) {
        return reference >= 0 ? value >= 0 : value <= 0;
    }

    private static double edge(Point from, Point to, Point point) {
        return edge(from, to, point.x, point.y);
    }

    private static double edge(Point from, Point to, double x, double y) {
        return (x - from.x) * (to.y - from.y) - (y - from.y) * (to.x - from.x);
    }

    private static double clamp(double value, double max) {
        return Math.clamp(value, 0.0, max);
    }

    public enum GradientDirection {
        VERTICAL {
            @Override
            double progress(double x, double y, int width, int height) {
                return normalize(y, height - 1.0);
            }
        },
        HORIZONTAL {
            @Override
            double progress(double x, double y, int width, int height) {
                return normalize(x, width - 1.0);
            }
        },
        DIAGONAL {
            @Override
            double progress(double x, double y, int width, int height) {
                final double max = Math.max(1.0, (width - 1.0) + (height - 1.0));
                return clamp((x + y) / max, 1.0);
            }
        },
        RADIAL {
            @Override
            double progress(double x, double y, int width, int height) {
                final double centerX = (width - 1.0) / 2.0;
                final double centerY = (height - 1.0) / 2.0;
                final double dx = x - centerX;
                final double dy = y - centerY;
                final double distance = Math.sqrt(dx * dx + dy * dy);
                final double maxDistance = Math.sqrt(centerX * centerX + centerY * centerY);
                return clamp(distance / Math.max(1.0, maxDistance), 1.0);
            }
        };

        abstract double progress(double x, double y, int width, int height);

        static double normalize(double value, double max) {
            return clamp(value / Math.max(1.0, max), 1.0);
        }
    }

    public enum StylePreset {
        CALM(0.34, 0, 0.02),
        BALANCED(DEFAULT_MESH_JITTER, DEFAULT_COLOR_BANDS, DEFAULT_FACE_COLOR_VARIANCE),
        WILD(0.62, 6, 0.16);

        public final double meshJitter;
        public final int colorBands;
        public final double faceColorVariance;

        StylePreset(double meshJitter, int colorBands, double faceColorVariance) {
            this.meshJitter = meshJitter;
            this.colorBands = colorBands;
            this.faceColorVariance = faceColorVariance;
        }
    }

    public static final class Builder {
        private int width = DEFAULT_WIDTH;
        private int height = DEFAULT_HEIGHT;
        private List<Color> gradientColors = List.of(DEFAULT_GRADIENT_FROM, DEFAULT_GRADIENT_TO);
        private GradientDirection gradientDirection = DEFAULT_GRADIENT_DIRECTION;
        private long seed = DEFAULT_SEED;
        private double detailLevel = DEFAULT_DETAIL_LEVEL;
        private double meshJitter = DEFAULT_MESH_JITTER;
        private int colorBands = DEFAULT_COLOR_BANDS;
        private double faceColorVariance = DEFAULT_FACE_COLOR_VARIANCE;

        private Builder() {
            stylePreset(DEFAULT_STYLE_PRESET);
        }

        /**
         * Sets the output image size in pixels.
         *
         * @return this builder for fluent configuration
         */
        public Builder size(int width, int height) {
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("width and height must be greater than 0");
            }
            this.width = width;
            this.height = height;
            return this;
        }

        /**
         * Sets the start color of the wallpaper gradient.
         *
         * @return this builder for fluent configuration
         */
        public Builder gradientFrom(Color gradientFrom) {
            final Color validatedColor = Objects.requireNonNull(gradientFrom, "gradientFrom must not be null");
            final Color endColor = gradientColors.size() > 1 ? gradientColors.getLast() : validatedColor;
            this.gradientColors = List.of(validatedColor, endColor);
            return this;
        }

        /**
         * Sets the end color of the wallpaper gradient.
         *
         * @return this builder for fluent configuration
         */
        public Builder gradientTo(Color gradientTo) {
            final Color validatedColor = Objects.requireNonNull(gradientTo, "gradientTo must not be null");
            final Color startColor = gradientColors.isEmpty() ? DEFAULT_GRADIENT_FROM : gradientColors.getFirst();
            this.gradientColors = List.of(startColor, validatedColor);
            return this;
        }

        /**
         * Sets the complete color palette used across the gradient.
         *
         * @return this builder for fluent configuration
         */
        public Builder gradientColors(Color... gradientColors) {
            Objects.requireNonNull(gradientColors, "gradientColors must not be null");
            if (gradientColors.length == 0) {
                throw new IllegalArgumentException("gradientColors must contain at least one color");
            }
            final var validatedColors = new Color[gradientColors.length];
            for (int index = 0; index < gradientColors.length; index++) {
                validatedColors[index] = Objects.requireNonNull(gradientColors[index], "gradientColors must not contain null values");
            }
            this.gradientColors = List.of(validatedColors);
            return this;
        }

        /**
         * Sets the complete color palette used across the gradient.
         *
         * @return this builder for fluent configuration
         */
        public Builder gradientColors(List<Color> gradientColors) {
            Objects.requireNonNull(gradientColors, "gradientColors must not be null");
            if (gradientColors.isEmpty()) {
                throw new IllegalArgumentException("gradientColors must contain at least one color");
            }
            this.gradientColors = gradientColors.stream()
                    .map(color -> Objects.requireNonNull(color, "gradientColors must not contain null values"))
                    .toList();
            return this;
        }

        /**
         * Defines how the gradient is distributed across the image.
         *
         * @return this builder for fluent configuration
         */
        public Builder gradientDirection(GradientDirection gradientDirection) {
            this.gradientDirection = Objects.requireNonNull(gradientDirection, "gradientDirection must not be null");
            return this;
        }

        /**
         * Sets the random seed for deterministic polygon generation.
         *
         * @return this builder for fluent configuration
         */
        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        /**
         * Adjusts the polygon detail level of the generated wallpaper.
         *
         * @return this builder for fluent configuration
         */
        public Builder detailLevel(double detailLevel) {
            if (!Double.isFinite(detailLevel) || detailLevel <= 0.0) {
                throw new IllegalArgumentException("detailLevel must be a finite value greater than 0");
            }
            this.detailLevel = detailLevel;
            return this;
        }

        public Builder meshJitter(double meshJitter) {
            if (!Double.isFinite(meshJitter) || meshJitter < 0.0 || meshJitter > 0.9) {
                throw new IllegalArgumentException("meshJitter must be a finite value between 0.0 and 0.9");
            }
            this.meshJitter = meshJitter;
            return this;
        }

        public Builder colorBands(int colorBands) {
            if (colorBands < 0) {
                throw new IllegalArgumentException("colorBands must be greater than or equal to 0");
            }
            this.colorBands = colorBands;
            return this;
        }

        public Builder faceColorVariance(double faceColorVariance) {
            if (!Double.isFinite(faceColorVariance) || faceColorVariance < 0.0 || faceColorVariance > 0.5) {
                throw new IllegalArgumentException("faceColorVariance must be a finite value between 0.0 and 0.5");
            }
            this.faceColorVariance = faceColorVariance;
            return this;
        }

        public Builder stylePreset(StylePreset stylePreset) {
            final StylePreset preset = Objects.requireNonNull(stylePreset, "stylePreset must not be null");
            this.meshJitter = preset.meshJitter;
            this.colorBands = preset.colorBands;
            this.faceColorVariance = preset.faceColorVariance;
            return this;
        }

        /**
         * Creates a configured wallpaper instance.
         *
         * @return the configured {@link PolygonWallpaper}
         */
        public PolygonWallpaper build() {
            return new PolygonWallpaper(this);
        }
    }

    private record Point(double x, double y) {
    }
}
