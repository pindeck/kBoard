package rkr.simplekeyboard.inputmethod.latin;

import android.content.SharedPreferences;
import android.service.textservice.SpellCheckerService;
import android.text.TextUtils;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat;
import rkr.simplekeyboard.inputmethod.latin.common.LocaleUtils;
import rkr.simplekeyboard.inputmethod.latin.gboard.WordDictionaryEngine;
import rkr.simplekeyboard.inputmethod.latin.settings.Settings;

/**
 * System SpellCheckerService backed by WordDictionaryEngine so Android text fields
 * highlight misspelled words with the system wavy underline and offer corrections.
 */
public final class LatinSpellCheckerService extends SpellCheckerService {

    @Override
    public Session createSession() {
        return new LatinSpellCheckerSession(this);
    }

    private static final class LatinSpellCheckerSession extends Session {
        private final LatinSpellCheckerService mService;
        private WordDictionaryEngine mDictionary;
        private String mLocaleTag = "en";

        LatinSpellCheckerSession(final LatinSpellCheckerService service) {
            mService = service;
        }

        @Override
        public void onCreate() {
            mDictionary = WordDictionaryEngine.Companion.getInstance(mService);
            ensureDictionaryLoaded();
        }

        private void ensureDictionaryLoaded() {
            if (mDictionary == null) return;
            final String rawLocale = getLocale();
            final Locale primary = !TextUtils.isEmpty(rawLocale)
                    ? LocaleUtils.constructLocaleFromString(rawLocale)
                    : Locale.ENGLISH;

            final SharedPreferences prefs = PreferenceManagerCompat.getDeviceSharedPreferences(mService);
            final boolean multilingual = Settings.readMultilingualTypingEnabled(prefs);
            final List<Locale> secondaryLocales = new ArrayList<>();
            if (multilingual) {
                RichInputMethodManager.init(mService);
                for (final Subtype st : RichInputMethodManager.getInstance().getEnabledSubtypes(false)) {
                    final Locale loc = st.getLocaleObject();
                    if (loc != null && !loc.equals(primary)) {
                        secondaryLocales.add(loc);
                    }
                }
            }
            mLocaleTag = WordDictionaryEngine.Companion.normalizeLang(primary.getLanguage());
            mDictionary.ensureLoaded(primary, secondaryLocales);
            mDictionary.ensureActiveLoadedSync();
        }

        @Override
        public SuggestionsInfo onGetSuggestions(final TextInfo textInfo, final int suggestionsLimit) {
            if (textInfo == null) {
                return new SuggestionsInfo(0, null);
            }
            final String word = textInfo.getText();
            if (TextUtils.isEmpty(word) || word.length() < 2) {
                return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY, null);
            }
            if (mDictionary == null || !shouldCheckWord(word)) {
                return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY, null);
            }
            ensureDictionaryLoaded();

            if (mDictionary.isKnownWord(word)) {
                return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY, null);
            }

            final int limit = suggestionsLimit > 0 ? Math.min(suggestionsLimit, 5) : 4;
            final List<String> suggestions = mDictionary.getCorrectionSuggestions(word, limit);
            if (suggestions.isEmpty()) {
                return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, null);
            }
            final int attrs = SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO
                    | SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS;
            return new SuggestionsInfo(attrs, suggestions.toArray(new String[0]));
        }

        private static boolean shouldCheckWord(final String word) {
            boolean hasUpper = false;
            boolean hasLower = false;
            for (int i = 0; i < word.length(); i++) {
                final char ch = word.charAt(i);
                if (Character.isDigit(ch)) {
                    return false;
                }
                if (Character.isLetter(ch)) {
                    if (Character.isUpperCase(ch)) hasUpper = true;
                    else hasLower = true;
                } else if (ch != '\'' && ch != '-') {
                    return false;
                }
            }
            // Skip ALL-CAPS acronyms such as NASA or URL tokens
            return !(hasUpper && !hasLower && word.length() >= 2);
        }
    }
}
