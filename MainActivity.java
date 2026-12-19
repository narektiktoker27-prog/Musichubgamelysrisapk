package com.musichub.player;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private static final int PICK_AUDIO = 41;
    private final ArrayList<Uri> songs = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private final Set<String> favorites = new HashSet<>();
    private SharedPreferences prefs;
    private LinearLayout list;
    private TextView nowPlaying;
    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("musichub", MODE_PRIVATE);
        loadSaved();
        buildUi();
        connectController();
    }

    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        return t;
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(18)); root.setBackgroundColor(0xFF090D0C);
        scroll.addView(root);
        TextView brand = text("MusicHub", 30, 0xFFFFFFFF); brand.setTypeface(null, 1); root.addView(brand);
        TextView sub = text("YOUR MUSIC. YOUR WORLD.", 11, 0xFF16A879); sub.setLetterSpacing(.16f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.topMargin=dp(4); root.addView(sub, sp);

        EditText search = new EditText(this); search.setSingleLine(true); search.setHint("Search your library...");
        search.setHintTextColor(0xFF7D8984); search.setTextColor(0xFFFFFFFF); search.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF16A879));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, dp(52)); ep.topMargin=dp(22); root.addView(search, ep);

        Button add = new Button(this); add.setText("+  IMPORT MUSIC"); add.setTextColor(0xFFFFFFFF);
        add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF087653));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, dp(52)); ap.topMargin=dp(14); root.addView(add, ap);
        add.setOnClickListener(v -> pickAudio());

        nowPlaying = text("NOT PLAYING", 12, 0xFFD6B56D);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin=dp(24); root.addView(nowPlaying, np);

        TextView heading = text("MY LIBRARY", 15, 0xFFFFFFFF); heading.setTypeface(null,1);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1,-2); hp.topMargin=dp(18); root.addView(heading,hp);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(10); root.addView(list,lp);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int start,int before,int count){ render(s.toString()); }
            public void afterTextChanged(android.text.Editable e){}
        });
        setContentView(scroll);
        render("");
    }

    private void pickAudio() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("audio/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, PICK_AUDIO);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,@Nullable Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode != PICK_AUDIO || resultCode != Activity.RESULT_OK || data == null) return;
        if(data.getClipData()!=null) {
            for(int n=0;n<data.getClipData().getItemCount();n++) addUri(data.getClipData().getItemAt(n).getUri(),data);
        } else if(data.getData()!=null) addUri(data.getData(),data);
        save(); render("");
    }
    private void addUri(Uri uri, Intent data) {
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch(Exception ignored) {}
        if(songs.contains(uri)) return;
        String name = uri.getLastPathSegment();
        try {
            android.database.Cursor c=getContentResolver().query(uri,null,null,null,null);
            if(c!=null){ int ix=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME); if(c.moveToFirst()&&ix>=0) name=c.getString(ix); c.close(); }
        } catch(Exception ignored) {}
        songs.add(uri); names.add(name==null?"Audio track":name);
    }
    private void connectController() {
        SessionToken token = new SessionToken(this,new ComponentName(this,PlaybackService.class));
        controllerFuture = new MediaController.Builder(this,token).buildAsync();
        controllerFuture.addListener(() -> {
            try { controller=controllerFuture.get(); } catch(Exception ignored) {}
        }, getMainExecutor());
    }
    private void play(int index) {
        if(controller==null) { Toast.makeText(this,"Player is starting. Tap again.",Toast.LENGTH_SHORT).show(); return; }
        controller.setMediaItem(MediaItem.fromUri(songs.get(index)));
        controller.prepare(); controller.play();
        nowPlaying.setText("NOW PLAYING  •  " + names.get(index));
    }
    private void render(String query) {
        if(list==null) return;
        list.removeAllViews();
        boolean any=false;
        for(int i=0;i<songs.size();i++) {
            final int index=i;
            String name=names.get(i);
            if(!name.toLowerCase().contains(query.toLowerCase())) continue;
            any=true;
            LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12),dp(10),dp(8),dp(10)); row.setBackgroundColor(0xFF151D1A);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2); rp.bottomMargin=dp(8); list.addView(row,rp);
            TextView title=text("♫  "+name,14,0xFFFFFFFF); title.setMaxLines(2);
            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            Button play=new Button(this); play.setText("▶"); play.setTextColor(0xFF16A879); play.setMinWidth(dp(44)); row.addView(play);
            play.setOnClickListener(v->play(index));
            Button fav=new Button(this); fav.setText(favorites.contains(songs.get(index).toString())?"♥":"♡");
            fav.setTextColor(0xFFD6B56D); fav.setMinWidth(dp(44)); row.addView(fav);
            fav.setOnClickListener(v->{String key=songs.get(index).toString(); if(!favorites.add(key))favorites.remove(key); save();render(query);});
            Button del=new Button(this); del.setText("×"); del.setTextColor(0xFFFF7777); del.setMinWidth(dp(40)); row.addView(del);
            del.setOnClickListener(v->{String key=songs.get(index).toString();songs.remove(index);names.remove(index);favorites.remove(key);save();render(query);});
        }
        if(!any) { TextView empty=text(songs.isEmpty()?"Your library is waiting for its first song.":"No matching tracks.",13,0xFF87938E); empty.setGravity(Gravity.CENTER); list.addView(empty); }
    }
    private void save() {
        SharedPreferences.Editor e=prefs.edit().putString("songs",join(songs)).putString("names",android.text.TextUtils.join("\n",names));
        e.putStringSet("favorites",new HashSet<>(favorites)); e.apply();
    }
    private String join(ArrayList<Uri> a){ArrayList<String> x=new ArrayList<>();for(Uri u:a)x.add(u.toString());return android.text.TextUtils.join("\n",x);}
    private void loadSaved(){
        String s=prefs.getString("songs","");String n=prefs.getString("names","");
        String[] us=s.isEmpty()?new String[0]:s.split("\n");String[] ns=n.isEmpty()?new String[0]:n.split("\n");
        for(int i=0;i<us.length;i++){songs.add(Uri.parse(us[i]));names.add(i<ns.length?ns[i]:"Audio track");}
        favorites.addAll(prefs.getStringSet("favorites",new HashSet<>()));
    }
    @Override protected void onDestroy(){if(controllerFuture!=null)MediaController.releaseFuture(controllerFuture);super.onDestroy();}
}
