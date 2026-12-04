package com.exemplo.meuslinks;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final int[] CORES = {0xFF8E24AA, 0xFF1E88E5, 0xFF00897B, 0xFFF4511E, 0xFF3949AB};
    private final List<JSONObject> links = new ArrayList<>();
    private LinearLayout lista;
    private String capaNova = "";
    private ImageView previa;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        carregar();
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(0xFF111111);

        LinearLayout topo = new LinearLayout(this);
        topo.setPadding(dp(16), dp(32), dp(16), dp(8));
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.addView(texto("MEUS LINKS", 24, 0xFFFFB300), new LinearLayout.LayoutParams(0, -2, 1));
        Button novo = new Button(this);
        novo.setText("+ Adicionar");
        novo.setOnClickListener(v -> editar(null, ""));
        topo.addView(novo);
        raiz.addView(topo);

        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(lista);
        raiz.addView(rolagem);
        setContentView(raiz);
        desenhar();
        if (b == null) receber(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) { super.onNewIntent(i); receber(i); }

    private void receber(Intent i) {
        if (!Intent.ACTION_SEND.equals(i.getAction())) return;
        String t = i.getStringExtra(Intent.EXTRA_TEXT);
        if (t == null) return;
        java.util.regex.Matcher m = android.util.Patterns.WEB_URL.matcher(t);
        editar(null, m.find() ? m.group() : t);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView texto(String s, int tamanho, int cor) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamanho);
        t.setTextColor(cor);
        return t;
    }

    private void carregar() {
        try {
            JSONArray a = new JSONArray(getPreferences(MODE_PRIVATE).getString("links", "[]"));
            for (int i = 0; i < a.length(); i++) links.add(a.getJSONObject(i));
        } catch (JSONException e) {
            Toast.makeText(this, "Erro ao ler os links", Toast.LENGTH_LONG).show();
        }
    }

    private void salvar() {
        getPreferences(MODE_PRIVATE).edit().putString("links", new JSONArray(links).toString()).apply();
        desenhar();
    }

    private void desenhar() {
        lista.removeAllViews();
        if (links.isEmpty()) {
            TextView vazio = texto("Toque em + Adicionar para salvar seu primeiro link.", 16, Color.LTGRAY);
            vazio.setPadding(dp(16), dp(40), dp(16), 0);
            lista.addView(vazio);
            return;
        }
        links.sort((a, c) -> Long.compare(c.optLong("quando"), a.optLong("quando")));
        lista.addView(cartao(links.get(0), -1, 220));

        Map<String, List<JSONObject>> grupos = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (JSONObject l : links)
            grupos.computeIfAbsent(l.optString("categoria"), k -> new ArrayList<>()).add(l);

        for (Map.Entry<String, List<JSONObject>> g : grupos.entrySet()) {
            TextView titulo = texto(g.getKey(), 18, Color.WHITE);
            titulo.setPadding(dp(16), dp(20), 0, dp(8));
            lista.addView(titulo);
            LinearLayout fila = new LinearLayout(this);
            fila.setPadding(dp(12), 0, dp(12), 0);
            for (JSONObject l : g.getValue()) fila.addView(cartao(l, 140, 190));
            HorizontalScrollView h = new HorizontalScrollView(this);
            h.addView(fila);
            lista.addView(h);
        }
    }

    private View cartao(JSONObject l, int largura, int altura) {
        FrameLayout c = new FrameLayout(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(largura < 0 ? -1 : dp(largura), dp(altura));
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        c.setLayoutParams(p);

        ImageView capa = new ImageView(this);
        capa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mostrarCapa(capa, l.optString("capa"), CORES[Math.floorMod(l.optString("categoria").hashCode(), CORES.length)]);
        c.addView(capa, new FrameLayout.LayoutParams(-1, -1));

        String data = new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR"))
                .format(new Date(l.optLong("quando")));
        TextView legenda = texto(l.optString("nome") + "\n" + data, 13, Color.WHITE);
        legenda.setPadding(dp(8), dp(24), dp(8), dp(8));
        legenda.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xF0000000, 0x00000000}));
        c.addView(legenda, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        c.setOnClickListener(v -> abrir(l.optString("url")));
        c.setOnLongClickListener(v -> { editar(l, ""); return true; });
        return c;
    }

    private void mostrarCapa(ImageView v, String nome, int cor) {
        v.setImageDrawable(null);
        v.setBackgroundColor(cor);
        if (nome.isEmpty()) return;
        String caminho = new File(getFilesDir(), nome).getPath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(caminho, o);
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 800) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        v.setImageBitmap(BitmapFactory.decodeFile(caminho, o));
    }

    private void abrir(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir", Toast.LENGTH_SHORT).show();
        }
    }

    private EditText campo(LinearLayout pai, String dica, String valor) {
        EditText e = new EditText(this);
        e.setHint(dica);
        e.setText(valor);
        e.setSingleLine(true);
        pai.addView(e);
        return e;
    }

    private Button botao(LinearLayout pai, String s) {
        Button b = new Button(this);
        b.setText(s);
        pai.addView(b);
        return b;
    }

    private void editar(JSONObject l, String urlInicial) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(20), dp(8), dp(20), 0);
        EditText nome = campo(f, "Nome", l == null ? "" : l.optString("nome"));
        EditText url = campo(f, "Link", l == null ? urlInicial : l.optString("url"));
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText categoria = campo(f, "Categoria", l == null ? "" : l.optString("categoria"));

        Calendar q = Calendar.getInstance();
        if (l != null) q.setTimeInMillis(l.optLong("quando"));
        Button data = botao(f, "");
        Button hora = botao(f, "");
        Runnable atualizar = () -> {
            data.setText("Data: " + new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(q.getTime()));
            hora.setText("Hora: " + new SimpleDateFormat("HH:mm", Locale.US).format(q.getTime()));
        };
        atualizar.run();
        data.setOnClickListener(v -> new DatePickerDialog(this, (x, a, m, d) -> {
            q.set(a, m, d);
            atualizar.run();
        }, q.get(Calendar.YEAR), q.get(Calendar.MONTH), q.get(Calendar.DAY_OF_MONTH)).show());
        hora.setOnClickListener(v -> new TimePickerDialog(this, (x, h, m) -> {
            q.set(Calendar.HOUR_OF_DAY, h);
            q.set(Calendar.MINUTE, m);
            atualizar.run();
        }, q.get(Calendar.HOUR_OF_DAY), q.get(Calendar.MINUTE), true).show());

        capaNova = l == null ? "" : l.optString("capa");
        previa = new ImageView(this);
        previa.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mostrarCapa(previa, capaNova, 0xFF333333);
        f.addView(previa, new LinearLayout.LayoutParams(dp(100), dp(130)));
        botao(f, "Escolher capa").setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, 1);
        });

        ScrollView s = new ScrollView(this);
        s.addView(f);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(l == null ? "Novo link" : "Editar link")
                .setView(s)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null);
        if (l != null) b.setNeutralButton("Excluir", (d, w) -> new AlertDialog.Builder(this)
                .setMessage("Excluir este link?")
                .setPositiveButton("Excluir", (x, y) -> { links.remove(l); salvar(); })
                .setNegativeButton("Cancelar", null).show());
        AlertDialog d = b.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String u = url.getText().toString().trim();
            if (u.isEmpty()) { url.setError("Informe o link"); return; }
            if (!u.matches("(?i)https?://.*")) u = "https://" + u;
            String n = nome.getText().toString().trim();
            String c = categoria.getText().toString().trim();
            try {
                JSONObject o = l == null ? new JSONObject() : l;
                o.put("nome", n.isEmpty() ? u : n).put("url", u)
                        .put("categoria", c.isEmpty() ? "Outros" : c)
                        .put("quando", q.getTimeInMillis()).put("capa", capaNova);
                if (l == null) links.add(o);
                salvar();
                d.dismiss();
            } catch (JSONException e) {
                Toast.makeText(this, "Erro ao salvar", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent dados) {
        if (pedido != 1 || resultado != RESULT_OK || dados == null) return;
        String nome = "capa_" + System.currentTimeMillis();
        try (InputStream in = getContentResolver().openInputStream(dados.getData())) {
            Files.copy(in, new File(getFilesDir(), nome).toPath());
            capaNova = nome;
            if (previa != null) mostrarCapa(previa, nome, 0xFF333333);
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir a imagem", Toast.LENGTH_SHORT).show();
        }
    }
}
