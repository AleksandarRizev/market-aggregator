package com.aleksandar.marketaggregator.scraper;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class KamPdfParser {

    static final int COLUMNS = 9;

    public record Row(String name, String price, String unitPrice, String description, String availability,
                      String regularPrice, String discount, String promoType, String promoPeriod) {
    }

    private record Glyph(float x, float y, float width, float height, String text) {
        float centerX() {
            return x + width / 2f;
        }

        float centerY() {
            return y - height / 2f;
        }
    }

    public List<Row> parse(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            Map<Integer, List<Glyph>> glyphsByPage = collectGlyphs(document);
            List<Row> rows = new ArrayList<>();
            float[] lastColumns = null;
            for (int pageIndex = 0; pageIndex < document.getNumberOfPages(); pageIndex++) {
                PDPage page = document.getPage(pageIndex);
                Rulings rulings = collectRulings(page);
                float[] columns = rulings.columnBoundaries();
                if (columns.length != COLUMNS + 1) {
                    if (lastColumns == null) {
                        log.debug("Kam PDF page {}: {} column boundaries, skipping", pageIndex + 1, columns.length);
                        continue;
                    }
                    columns = lastColumns;
                }
                lastColumns = columns;
                rows.addAll(extractRows(rulings.rowBoundaries(), columns,
                        glyphsByPage.getOrDefault(pageIndex + 1, List.of())));
            }
            return rows;
        } catch (IOException e) {
            throw new ScraperException("Kam: cannot read PDF price list (" + e.getMessage() + ")", e);
        }
    }

    private Map<Integer, List<Glyph>> collectGlyphs(PDDocument document) throws IOException {
        Map<Integer, List<Glyph>> glyphs = new HashMap<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void processTextPosition(TextPosition t) {
                String unicode = t.getUnicode();
                if (unicode == null || unicode.isEmpty()) {
                    return;
                }
                glyphs.computeIfAbsent(getCurrentPageNo(), k -> new ArrayList<>())
                        .add(new Glyph(t.getXDirAdj(), t.getYDirAdj(), t.getWidthDirAdj(), t.getHeightDir(), unicode));
            }
        };
        stripper.setSortByPosition(false);
        stripper.getText(document);
        return glyphs;
    }

    private record Rulings(List<Float> horizontal, List<Float> vertical) {

        float[] rowBoundaries() {
            return cluster(horizontal, 1.5f);
        }

        float[] columnBoundaries() {
            return cluster(vertical, 2.0f);
        }
    }

    private Rulings collectRulings(PDPage page) throws IOException {
        PDRectangle box = page.getMediaBox();
        float pageTop = box.getUpperRightY();
        float pageWidth = box.getWidth();
        List<Float> horizontal = new ArrayList<>();
        List<Float> vertical = new ArrayList<>();

        PDFGraphicsStreamEngine engine = new PDFGraphicsStreamEngine(page) {
            private Point2D current = new Point2D.Float();

            private void addSegment(double x0, double y0, double x1, double y1) {
                double dx = Math.abs(x1 - x0);
                double dy = Math.abs(y1 - y0);
                if (dy < 1.0 && dx > pageWidth * 0.3) {
                    horizontal.add((float) (pageTop - (y0 + y1) / 2));
                } else if (dx < 1.0 && dy > 4.0) {
                    vertical.add((float) ((x0 + x1) / 2));
                }
            }

            @Override
            public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
                double width = Math.abs(p2.getX() - p0.getX());
                double height = Math.abs(p2.getY() - p0.getY());
                if (height < 2.0 || width < 2.0) {
                    addSegment(p0.getX(), p0.getY(), p2.getX(), p2.getY());
                }
            }

            @Override
            public void moveTo(float x, float y) {
                current = new Point2D.Float(x, y);
            }

            @Override
            public void lineTo(float x, float y) {
                addSegment(current.getX(), current.getY(), x, y);
                current = new Point2D.Float(x, y);
            }

            @Override
            public Point2D getCurrentPoint() {
                return current;
            }

            @Override
            public void drawImage(PDImage pdImage) {
            }

            @Override
            public void clip(int windingRule) {
            }

            @Override
            public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
                current = new Point2D.Float(x3, y3);
            }

            @Override
            public void closePath() {
            }

            @Override
            public void endPath() {
            }

            @Override
            public void strokePath() {
            }

            @Override
            public void fillPath(int windingRule) {
            }

            @Override
            public void fillAndStrokePath(int windingRule) {
            }

            @Override
            public void shadingFill(COSName shadingName) {
            }
        };
        engine.processPage(page);
        return new Rulings(horizontal, vertical);
    }

    private static float[] cluster(List<Float> values, float tolerance) {
        List<Float> sorted = new ArrayList<>(values);
        sorted.sort(Float::compare);
        List<Float> result = new ArrayList<>();
        float sum = 0;
        int count = 0;
        float last = Float.NaN;
        for (float v : sorted) {
            if (count > 0 && v - last > tolerance) {
                result.add(sum / count);
                sum = 0;
                count = 0;
            }
            sum += v;
            count++;
            last = v;
        }
        if (count > 0) {
            result.add(sum / count);
        }
        float[] array = new float[result.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = result.get(i);
        }
        return array;
    }

    private List<Row> extractRows(float[] rowLines, float[] columnLines, List<Glyph> glyphs) {
        int rowCount = rowLines.length - 1;
        if (rowCount <= 0 || glyphs.isEmpty()) {
            return List.of();
        }
        @SuppressWarnings("unchecked")
        List<Glyph>[][] cells = new List[rowCount][COLUMNS];
        for (Glyph glyph : glyphs) {
            int row = indexOf(rowLines, glyph.centerY());
            int column = indexOf(columnLines, glyph.centerX());
            if (row < 0 || column < 0 || column >= COLUMNS) {
                continue;
            }
            if (cells[row][column] == null) {
                cells[row][column] = new ArrayList<>();
            }
            cells[row][column].add(glyph);
        }

        List<Row> rows = new ArrayList<>();
        for (List<Glyph>[] rowCells : cells) {
            String[] text = new String[COLUMNS];
            for (int c = 0; c < COLUMNS; c++) {
                text[c] = cellText(rowCells[c]);
            }
            if (text[0].isEmpty() || !text[1].matches(".*\\d.*")) {
                continue;
            }
            rows.add(new Row(text[0], text[1], text[2], text[3], text[4], text[5], text[6], text[7], text[8]));
        }
        return rows;
    }

    private static int indexOf(float[] lines, float value) {
        for (int i = 0; i < lines.length - 1; i++) {
            if (value >= lines[i] && value < lines[i + 1]) {
                return i;
            }
        }
        return -1;
    }

    private static String cellText(List<Glyph> glyphs) {
        if (glyphs == null || glyphs.isEmpty()) {
            return "";
        }
        List<Glyph> sorted = new ArrayList<>(glyphs);
        sorted.sort(Comparator.comparing(Glyph::y));

        List<List<Glyph>> lines = new ArrayList<>();
        List<Glyph> currentLine = new ArrayList<>();
        float lineY = Float.NaN;
        for (Glyph g : sorted) {
            if (!currentLine.isEmpty() && Math.abs(g.y() - lineY) > Math.max(1.5f, g.height() * 0.5f)) {
                lines.add(currentLine);
                currentLine = new ArrayList<>();
            }
            if (currentLine.isEmpty()) {
                lineY = g.y();
            }
            currentLine.add(g);
        }
        lines.add(currentLine);

        StringBuilder sb = new StringBuilder();
        for (List<Glyph> line : lines) {
            line.sort(Comparator.comparing(Glyph::x));
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            Glyph previous = null;
            for (Glyph g : line) {
                if (previous != null) {
                    float gap = g.x() - (previous.x() + previous.width());
                    if (gap > Math.max(0.8f, previous.width() * 0.3f)) {
                        sb.append(' ');
                    }
                }
                sb.append(g.text());
                previous = g;
            }
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }
}
