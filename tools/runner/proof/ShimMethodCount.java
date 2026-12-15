// T-263 기준 메서드 SHIM 세기(12-05 0af8c710 에서 18,291/47,405 그대로 재현). 실행: java -cp asm-9.x.jar:. ShimMethodCount <furnace-compat-shells.jar> <furnace-compat-paper.jar>  — "all" 줄이 T-263 기준, "nosyn-noclinit" 줄이 람다·정적 초기화 뺀 안정 기준.
import java.util.*; import java.util.zip.*; import org.objectweb.asm.*;
public class ShimMethodCount {
 public static void main(String[] a) throws Exception {
  Map<String,byte[]> cls = new LinkedHashMap<>();
  for (String j : a) try (ZipFile z = new ZipFile(j)) { for (var en = z.entries(); en.hasMoreElements();) { var e = en.nextElement(); String n=e.getName();
   if (!n.endsWith(".class") || !(n.startsWith("net/minecraft/")||n.startsWith("com/mojang/")) ) continue; cls.putIfAbsent(n, z.getInputStream(e).readAllBytes()); } }
  // 변형별 세기: [0]전체 body, [1] 던짐 / [2] synthetic 빼고 body, [3] 던짐 / [4] synthetic·<clinit> 빼고, [5] 던짐 / [6] 위+<init> 빼고 [7]
  long[] c = new long[8]; int[] classes={0};
  for (var en : cls.entrySet()) { classes[0]++;
   new ClassReader(en.getValue()).accept(new ClassVisitor(Opcodes.ASM9){
    public MethodVisitor visitMethod(int acc,String n,String d,String s,String[] x){
     if ((acc&(Opcodes.ACC_ABSTRACT|Opcodes.ACC_NATIVE))!=0) return null;
     boolean syn=(acc&Opcodes.ACC_SYNTHETIC)!=0, cl=n.equals("<clinit>"), in=n.equals("<init>");
     return new MethodVisitor(Opcodes.ASM9){ boolean th;
      public void visitMethodInsn(int op,String o,String nm,String ds,boolean itf){ if(o.equals("org/domi/furnace/compat/nms/NmsShell")&&nm.startsWith("unsupported")) th=true; }
      public void visitEnd(){ int t=th?1:0; c[0]++; c[1]+=t; if(!syn){c[2]++;c[3]+=t; if(!cl){c[4]++;c[5]+=t; if(!in){c[6]++;c[7]+=t;}}} }
     };}},0);
  }
  System.out.println("classes="+classes[0]);
  String[] lab={"all","nosyn","nosyn-noclinit","nosyn-noclinit-noinit"};
  for(int i=0;i<4;i++) System.out.println(lab[i]+": total="+c[2*i]+" throw="+c[2*i+1]+" live="+(c[2*i]-c[2*i+1]));
 }}
