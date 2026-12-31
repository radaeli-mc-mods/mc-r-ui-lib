package com.radaeli.ruilib.ui.graph;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Finds choices by what was typed, whatever the accents and the case. */
final class ChoiceSearch {
    private ChoiceSearch() {
    }

    static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip();
    }

    /** Every word has to be somewhere. What starts with the query comes first, then what has a word that does. */
    static List<NodeChoice> find(List<NodeChoice> choices, String query) {
        String wanted = plain(query);
        String[] words = wanted.split("\\s+");
        record Found(NodeChoice choice, int rank) {
        }
        List<Found> found = new ArrayList<>();
        for (NodeChoice choice : choices) {
            String label = plain(choice.label().getString());
            String all = label + ' ' + plain(choice.detail().getString()) + ' ' + plain(choice.category().getString()) + ' ' + plain(choice.keywords());
            boolean fits = true;
            for (String word : words) fits &= all.contains(word);
            if (fits) found.add(new Found(choice, label.startsWith(wanted) ? 0 : (' ' + label).contains(' ' + wanted) ? 1 : label.contains(wanted) ? 2 : 3));
        }
        found.sort(Comparator.comparingInt(Found::rank));
        return found.stream().map(Found::choice).toList();
    }
}
