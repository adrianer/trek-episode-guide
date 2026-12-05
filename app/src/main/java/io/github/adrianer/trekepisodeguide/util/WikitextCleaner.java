/*******************************************************************************
 * Copyright 2026 The Trek Episode Guide contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 ******************************************************************************/
package io.github.adrianer.trekepisodeguide.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.text.Html;

/**
 * Converts Memory Alpha wikitext into readable plain text. There is no length
 * cap here: the caller receives the complete Summary section.
 */
public final class WikitextCleaner {

    private static final Pattern COMMENT_PATTERN = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    private static final Pattern MEDIA_LINK_PATTERN = Pattern.compile(
            "\\[\\[(?:File|Image|Category):.*?\\]\\]", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TEMPLATE_PATTERN = Pattern.compile("\\{\\{([^{}]*)\\}\\}");
    private static final Pattern REF_PATTERN = Pattern.compile("<ref[^>]*>.*?</ref>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern SELF_CLOSING_REF_PATTERN = Pattern.compile("<ref[^>]*/>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_PATTERN = Pattern.compile("\\[\\[([^\\[\\]]+)\\]\\]");
    private static final Pattern EXTERNAL_LINK_PATTERN = Pattern.compile(
            "\\[https?://[^\\s\\]]+ ([^\\]]+)\\]");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern HEADING_PATTERN = Pattern.compile("^=+.*?=+\\s*$",
            Pattern.MULTILINE);
    private static final Pattern POSSESSIVE_PATTERN = Pattern.compile("(?<=\\w)''(?=\\w)");
    private static final Pattern LEVEL_TWO_HEADING_PATTERN = Pattern.compile(
            "^==[^=].*?==\\s*$", Pattern.MULTILINE);
    private static final String NEWLINE_MARKER = "\uE000";

    private WikitextCleaner() {
    }

    public static String extractDescription(String wikitext) {
        Matcher firstHeading = LEVEL_TWO_HEADING_PATTERN.matcher(wikitext);
        String leadSection = firstHeading.find()
                ? wikitext.substring(0, firstHeading.start())
                : wikitext;

        Matcher summary = Pattern.compile("^==\\s*Summary\\s*==\\s*$",
                Pattern.CASE_INSENSITIVE | Pattern.MULTILINE).matcher(wikitext);
        String summaryText = "";
        if (summary.find()) {
            int start = summary.end();
            Matcher nextHeading = LEVEL_TWO_HEADING_PATTERN.matcher(wikitext.substring(start));
            String summarySection = nextHeading.find()
                    ? wikitext.substring(start, start + nextHeading.start())
                    : wikitext.substring(start);
            summaryText = descriptionFromSection(summarySection);
        }

        String leadText = descriptionFromSection(leadSection);

        if (summaryText.length() >= 200) {
            return summaryText;
        }
        if (leadText.length() > summaryText.length()) {
            return leadText;
        }
        return summaryText;
    }

    private static String descriptionFromSection(String section) {
        String text = clean(section);
        String[] paragraphs = text.split("\\n\\s*\\n");

        List<String> useful = new ArrayList<String>();
        for (String paragraph : paragraphs) {
            String trimmed = paragraph.trim();
            if (trimmed.length() < 40) {
                continue;
            }
            String lower = trimmed.toLowerCase(Locale.US);
            if (lower.startsWith("this article")
                    || lower.startsWith("for the")
                    || lower.startsWith("see ")) {
                continue;
            }
            useful.add(trimmed);
        }

        StringBuilder builder = new StringBuilder();
        for (String paragraph : useful) {
            if (builder.length() > 0) {
                builder.append("\n\n");
            }
            builder.append(paragraph);
        }
        return builder.toString().trim();
    }

    private static String clean(String text) {
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        text = COMMENT_PATTERN.matcher(text).replaceAll("");
        text = MEDIA_LINK_PATTERN.matcher(text).replaceAll("");

        String previous;
        do {
            previous = text;
            Matcher matcher = TEMPLATE_PATTERN.matcher(text);
            StringBuffer buffer = new StringBuffer();
            while (matcher.find()) {
                matcher.appendReplacement(buffer,
                        Matcher.quoteReplacement(replaceTemplate(matcher.group(1))));
            }
            matcher.appendTail(buffer);
            text = buffer.toString();
        } while (!previous.equals(text));

        text = REF_PATTERN.matcher(text).replaceAll("");
        text = SELF_CLOSING_REF_PATTERN.matcher(text).replaceAll("");

        Matcher linkMatcher = LINK_PATTERN.matcher(text);
        StringBuffer linkBuffer = new StringBuffer();
        while (linkMatcher.find()) {
            String target = linkMatcher.group(1);
            int pipe = target.lastIndexOf('|');
            if (pipe >= 0) {
                target = target.substring(pipe + 1);
            }
            linkMatcher.appendReplacement(linkBuffer, Matcher.quoteReplacement(target));
        }
        linkMatcher.appendTail(linkBuffer);
        text = linkBuffer.toString();

        text = EXTERNAL_LINK_PATTERN.matcher(text).replaceAll("$1");
        text = HTML_TAG_PATTERN.matcher(text).replaceAll("");
        text = text.replace("[[", "").replace("]]", "")
                .replace("{{", "").replace("}}", "");
        text = POSSESSIVE_PATTERN.matcher(text).replaceAll("'");
        text = text.replace("'''", "").replace("''", "");
        text = HEADING_PATTERN.matcher(text).replaceAll("");

        // Html.fromHtml collapses literal newlines. Protect paragraph and line
        // breaks while decoding HTML entities.
        text = Html.fromHtml(text.replace("\n", NEWLINE_MARKER)).toString();
        text = text.replace(NEWLINE_MARKER, "\n");

        String[] lines = text.split("\n", -1);
        StringBuilder cleaned = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.length() == 0) {
                cleaned.append('\n');
                continue;
            }
            if (trimmed.startsWith(":") || trimmed.startsWith(">")) {
                continue;
            }
            cleaned.append(trimmed).append('\n');
        }

        text = cleaned.toString().replaceAll("[ \\t]+", " ");
        text = text.replaceAll("\\n{3,}", "\n\n");
        return text.trim();
    }

    private static String replaceTemplate(String body) {
        String[] parts = body.split("\\|", -1);
        String name = parts[0].trim().toLowerCase(Locale.US);

        List<String> arguments = new ArrayList<String>();
        for (int i = 1; i < parts.length; i++) {
            String argument = parts[i].trim();
            if (argument.length() > 0) {
                arguments.add(argument);
            }
        }

        if (name.equals("uss") || name.equals("iss")) {
            return arguments.isEmpty() ? "" : arguments.get(0);
        }
        if (name.equals("dis") || name.equals("disambig")) {
            return arguments.isEmpty() ? "" : arguments.get(0);
        }
        if (name.equals("mu") || name.equals("e") || name.equals("s")
                || name.equals("y") || name.equals("b") || name.equals("class")
                || name.equals("small") || name.equals("alt") || name.equals("l")) {
            return arguments.isEmpty() ? "" : arguments.get(arguments.size() - 1);
        }
        if (name.equals("enterprise") || name.equals("voyager")
                || name.equals("defiant") || name.equals("discovery")) {
            return parts[0];
        }
        if (name.equals("'")) {
            return "'";
        }
        if (name.equals("nbsp")) {
            return " ";
        }

        if (arguments.isEmpty()) {
            if (isMetadataTemplate(name)) {
                return "";
            }
            if (name.equals("tos") || name.equals("tas") || name.equals("tng")
                    || name.equals("ds9") || name.equals("voy") || name.equals("ent")
                    || name.equals("dis") || name.equals("pic") || name.equals("ld")
                    || name.equals("pro") || name.equals("snw") || name.equals("sa")) {
                return name.toUpperCase(Locale.US);
            }

            String aliases = noArgumentAlias(name);
            if (aliases != null) {
                return aliases;
            }
            return titleCase(parts[0]);
        }

        return "";
    }

    private static boolean isMetadataTemplate(String name) {
        return name.startsWith("spoiler")
                || name.equals("real world")
                || name.equals("realworld")
                || name.equals("clear")
                || name.equals("void")
                || name.equals("-")
                || name.equals("disambiguation")
                || name.equals("otheruses")
                || name.equals("about")
                || name.equals("cleanup")
                || name.equals("update")
                || name.equals("pna")
                || name.equals("toc");
    }

    private static String noArgumentAlias(String name) {
        if ("padd".equals(name)) {
            return "PADD";
        }
        if ("co2".equals(name)) {
            return "CO2";
        }
        if ("enterprisenx".equals(name)) {
            return "Enterprise";
        }
        if ("columbianx".equals(name)) {
            return "Columbia";
        }
        if ("warship voyager".equals(name)) {
            return "Voyager";
        }
        if ("negh'var warship".equals(name)) {
            return "Negh'Var";
        }
        return null;
    }

    private static String titleCase(String value) {
        String[] words = value.split(" ");
        StringBuilder builder = new StringBuilder();
        for (String word : words) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            if (word.length() == 0) {
                continue;
            }
            builder.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) {
                builder.append(word.substring(1));
            }
        }
        return builder.toString();
    }

}
