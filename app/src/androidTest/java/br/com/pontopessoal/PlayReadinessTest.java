package br.com.pontopessoal;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PlayReadinessTest {
    private Context context;
    @Before public void resetDebugData() {
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue("Testes só no pacote debug",context.getPackageName().endsWith(".debug"));
        context.getSharedPreferences("ponto_v1",Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("ponto_dev_v1",Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("ponto_v1",Context.MODE_PRIVATE).edit().putBoolean("asked_notifications",true).commit();
        if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(context.getPackageName(),Manifest.permission.POST_NOTIFICATIONS);
    }
    private View find(View root,String text) {
        if(text.contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;
        if(root instanceof TextView && text.contentEquals(((TextView)root).getText()))return root;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){
            View hit=find(((ViewGroup)root).getChildAt(i),text);if(hit!=null)return hit;
        }
        return null;
    }
    private View root(Activity a){return a.findViewById(android.R.id.content);}
    private void tap(ActivityScenario<MainActivity> s,String text) {
        s.onActivity(a->{View v=find(root(a),text);assertNotNull(text,v);while(!v.isClickable() && v.getParent() instanceof View)v=(View)v.getParent();assertTrue(v.performClick());});
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    private void visible(ActivityScenario<MainActivity> s,String text){s.onActivity(a->assertNotNull(text,find(root(a),text)));}
    private void capture(String name)throws IOException {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        Bitmap image=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        assertNotNull(image);
        try(OutputStream out=new FileOutputStream(new File(context.getFilesDir(),name+".png"))){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
        finally{image.recycle();}
    }
    @Test public void navigationInsetsAndStoreScreens()throws Exception {
        try(ActivityScenario<MainActivity> s=ActivityScenario.launch(MainActivity.class)){
            visible(s,"Registrar entrada");
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            s.onActivity(a->{
                if(Build.VERSION.SDK_INT>=35){
                    View child=((ViewGroup)root(a)).getChildAt(0);
                    WindowInsets insets=child.getRootWindowInsets();
                    assertNotNull(insets);
                    assertTrue(child.getPaddingTop()>=insets.getInsets(WindowInsets.Type.systemBars()).top);
                    assertTrue(child.getPaddingBottom()>=insets.getInsets(WindowInsets.Type.systemBars()).bottom);
                }
            });
            capture("01-hoje");
            tap(s,"Histórico");visible(s,"Saldo do mês");capture("02-historico");
            tap(s,"Ajustes");visible(s,"Dados e privacidade");capture("03-ajustes");
            tap(s,"Dados e privacidade");visible(s,"Criar backup JSON");visible(s,"Restaurar backup JSON");visible(s,"Política de privacidade");
            tap(s,"Voltar para Ajustes");tap(s,"Calendário de trabalho");visible(s,"Alterar localidade da empresa");visible(s,"Feriados fixos personalizados");
            capture("04-calendario");
        }
    }
    @Test public void localRestorePreservesDevAndValidatedData()throws Exception {
        Store store=new Store(context);
        java.time.LocalDate d=java.time.LocalDate.of(2026,12,21);
        assertTrue(store.save(d,new int[]{510,720,810,1080}));
        Map<String,Object> backup=BackupCodec.decode(BackupCodec.encode(store.prefs.getAll()));
        DevNotifications.setEnabled(context,true);
        assertTrue(store.save(d,new int[]{-1,-1,-1,-1}));
        assertTrue(store.restoreSnapshot(backup));
        assertArrayEquals(new int[]{510,720,810,1080},store.read(d));
        assertEquals(480,store.dayTarget(d));
        assertTrue(DevNotifications.enabled(context));
        DevNotifications.setEnabled(context,false);
    }
}
