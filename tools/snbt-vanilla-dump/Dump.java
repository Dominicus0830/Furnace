import com.mojang.brigadier.StringReader;
import java.nio.file.*;
import net.minecraft.nbt.*;
public class Dump {
  public static void main(String[] a) throws Exception {
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
    TagParser<Tag> p = TagParser.create(NbtOps.INSTANCE);
    var out = new java.io.PrintStream(new java.io.FileOutputStream(a[1]), false, "UTF-8");
    for (String line : Files.readAllLines(Path.of(a[0]))) {
      String res;
      try {
        StringReader r = new StringReader(line);
        Tag t = p.parseAsArgument(r);
        res = "OK\t" + t + "\t" + r.getCursor();
      } catch (StackOverflowError e) { res = "ERR\toverflow"; }
      catch (Exception e) { res = "ERR\t" + e.getMessage(); }
      out.println(line + "\t" + res.replace("\n", "\\n").replace("\r", "\\r"));
    }
    out.close();
  }
}
