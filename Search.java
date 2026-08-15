import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
public class Search {
    public static void main(String[] args) throws Exception {
        Files.walk(Paths.get("C:/Users/matis/IdeaProjects/PSDK/src/main/resources")).filter(Files::isRegularFile).forEach(p -> {
            try {
                String c = new String(Files.readAllBytes(p));
                if (c.contains("\u201C") || c.contains("\u201D")) {
                    System.out.println("FOUND IN: " + p);
                }
            } catch (Exception e) {}
        });
    }
}
