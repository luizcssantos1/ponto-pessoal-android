package br.com.pontopessoal;
import org.junit.Test;
import static org.junit.Assert.*;
public class HoursTest {
 @Test public void jornada(){assertEquals(480,Hours.worked(new int[]{510,720,810,1080}));}
 @Test public void extra(){assertEquals(30,Hours.worked(new int[]{510,720,810,1110})-480);}
 @Test public void incompleto(){assertEquals(-1,Hours.worked(new int[]{480,720,-1,-1}));}
 @Test public void ordem(){assertFalse(Hours.valid(new int[]{480,460,780,1020}));}
 @Test public void saida(){assertEquals(1080,Hours.expectedExit(new int[]{510,720,810,-1},480));}
 @Test public void parcial(){assertEquals(300,Hours.partial(new int[]{480,720,780,-1},840));}
 @Test public void parcialComLacuna(){assertEquals(60,Hours.partial(new int[]{480,-1,780,-1},840));}
 @Test public void atraso(){assertEquals(1095,Hours.expectedExit(new int[]{525,720,810,-1},480));}
 @Test public void almocoProlongado(){assertEquals(1100,Hours.expectedExit(new int[]{510,720,830,-1},480));}
 @Test public void saidaAntecipada(){assertEquals(-15,Hours.worked(new int[]{510,720,810,1065})-480);}
 @Test public void madrugada(){assertEquals(-1,Hours.expectedExit(new int[]{1200,1260,1320,-1},480));}
 @Test public void almocoFlexivel(){assertEquals(827,Hours.expectedReturn(new int[]{510,737,-1,-1},90));}
 @Test public void semSaidaAlmoco(){assertEquals(-1,Hours.expectedReturn(new int[]{510,-1,-1,-1},90));}
 @Test public void intervaloAtivo(){assertTrue(Hours.lunchActive(new int[]{510,780,-1,-1}));assertFalse(Hours.lunchActive(new int[]{510,780,870,-1}));}
 @Test public void retornoForaDoDia(){assertEquals(-1,Hours.expectedReturn(new int[]{510,1400,-1,-1},90));}
 @Test public void saidaComAlmocoVariavel(){assertEquals(1080,Hours.expectedExit(new int[]{510,737,827,-1},480));}
}
