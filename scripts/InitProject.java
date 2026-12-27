import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Renames this template to your own project. Run once, from the repository root:
 *
 * <pre>java scripts/InitProject.java my-shop com.example.myshop</pre>
 */
class InitProject {

  private static final String TEMPLATE_NAME = "petcare";
  private static final String TEMPLATE_PACKAGE = "com.petcare";
  private static final Set<String> SKIPPED_DIRECTORIES = Set.of(".git", ".gradle", ".idea", "build");

  public static void main(String[] args) throws IOException {
    if (args.length != 2
        || !args[0].matches("[a-z][a-z0-9]*(-[a-z0-9]+)*")
        || !args[1].matches("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+")) {
      fail("Usage: java scripts/InitProject.java <project-name> <base.package>\n"
          + "Example: java scripts/InitProject.java my-shop com.example.myshop");
    }
    var root = Path.of("").toAbsolutePath();
    if (!Files.exists(root.resolve("scripts/InitProject.java"))) {
      fail("Run this from the repository root.");
    }

    var files = projectFiles(root);
    for (var file : files) {
      replaceNames(file, args[0], args[1]);
    }
    for (var file : files) {
      move(root, file, args[0], args[1]);
    }
    System.out.println("Renamed to " + args[0] + " (" + args[1] + ").");
    System.out.println("Next: ./gradlew spotlessApply check, then delete the scripts directory.");
  }

  private static List<Path> projectFiles(Path root) throws IOException {
    var files = new ArrayList<Path>();
    Files.walkFileTree(
        root,
        new SimpleFileVisitor<>() {
          @Override
          public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) {
            // Only the script itself lives in scripts/, and it must keep the old names.
            return SKIPPED_DIRECTORIES.contains(dir.getFileName().toString())
                    || dir.equals(root.resolve("scripts"))
                ? FileVisitResult.SKIP_SUBTREE
                : FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
            files.add(file);
            return FileVisitResult.CONTINUE;
          }
        });
    return files;
  }

  private static void replaceNames(Path file, String name, String basePackage) throws IOException {
    String before;
    try {
      before = Files.readString(file);
    } catch (MalformedInputException e) {
      return; // binary, such as gradle-wrapper.jar
    }
    // The package goes first, through a marker, so that a new package containing the old
    // project name is not replaced a second time.
    var after =
        before
            .replace(TEMPLATE_PACKAGE, "\0")
            .replace(TEMPLATE_NAME, name)
            .replace("\0", basePackage);
    if (!after.equals(before)) {
      Files.writeString(file, after);
    }
  }

  private static void move(Path root, Path file, String name, String basePackage)
      throws IOException {
    var before = root.relativize(file).toString().replace('\\', '/');
    var after =
        before
            .replace(TEMPLATE_PACKAGE.replace('.', '/'), "\0")
            .replace(TEMPLATE_NAME, name)
            .replace("\0", basePackage.replace('.', '/'));
    if (after.equals(before)) {
      return;
    }
    var target = root.resolve(after);
    Files.createDirectories(target.getParent());
    Files.move(file, target);
    // Remove directories the move left empty.
    for (var dir = file.getParent(); !dir.equals(root) && isEmpty(dir); dir = dir.getParent()) {
      Files.delete(dir);
    }
  }

  private static boolean isEmpty(Path dir) throws IOException {
    try (var entries = Files.list(dir)) {
      return entries.findAny().isEmpty();
    }
  }

  private static void fail(String message) {
    System.err.println(message);
    System.exit(1);
  }
}
