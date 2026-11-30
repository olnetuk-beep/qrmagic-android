package uk.co.qrmagic.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** The last QR codes scanned or made, kept only on this phone. */
final class History {
    static final class Item {
        final String text;
        final boolean made;

        Item(String text, boolean made) {
            this.text = text;
            this.made = made;
        }
    }

    private static final int LIMIT = 50;

    private History() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("history", Context.MODE_PRIVATE);
    }

    static List<Item> list(Context c) {
        List<Item> items = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                items.add(new Item(o.getString("text"), o.getBoolean("made")));
            }
        } catch (JSONException e) {
            items.clear();
        }
        return items;
    }

    static void add(Context c, String text, boolean made) {
        List<Item> items = list(c);
        items.removeIf(i -> i.text.equals(text) && i.made == made);
        items.add(0, new Item(text, made));
        JSONArray a = new JSONArray();
        try {
            for (Item i : items.subList(0, Math.min(items.size(), LIMIT))) {
                a.put(new JSONObject().put("text", i.text).put("made", i.made));
            }
        } catch (JSONException e) {
            return;
        }
        prefs(c).edit().putString("items", a.toString()).apply();
    }

    static void clear(Context c) {
        prefs(c).edit().clear().apply();
    }
}
