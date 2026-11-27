package finance.close.management.core;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Server-side file-name policy for the phase-3 financial document attachments.
 *
 * <p>The name that the browser reports is only a hint. The server reduces it to one plain file
 * name that</p>
 * <ul>
 *   <li>carries no directory part, so an upload cannot address anything outside the document
 *       register;</li>
 *   <li>contains only letters, digits, spaces and unambiguous punctuation, so it is safe in a SQL
 *       parameter, in a {@code Content-Disposition} header and on a Windows or Linux client;</li>
 *   <li>keeps a PDF, PNG or JPG extension that matches the stored bytes; and</li>
 *   <li>fits {@code financial_document_file.filename}, which is {@code VARCHAR(180)}. MySQL 8
 *       rejects a longer value with error 1406 instead of trimming it, so the whole name - not
 *       just the stem - must fit.</li>
 * </ul>
 *
 * <p>Because the column is a character column in a {@code utf8mb4} database, letters outside ASCII
 * are preserved; typographic punctuation is folded to its ASCII equivalent first. The class has no
 * database, JSF or Ivy dependency, so the policy is covered by plain unit checks.</p>
 */
public final class DocumentFileNames {

  /** {@code financial_document_file.filename} is {@code VARCHAR(180)}: the complete name must fit. */
  public static final int MAX_LENGTH = 180;

  /** Used when the client name has no usable stem, for example {@code ".pdf"}. */
  public static final String DEFAULT_STEM = "document";

  private static final String[] SUPPORTED_EXTENSIONS = { "pdf", "png", "jpg", "jpeg" };

  private static final String ALLOWED_PUNCTUATION = " ._()[]-+'&,#@%!";

  private DocumentFileNames() {
  }

  /**
   * Returns the file name the server stores and later sends back on download.
   *
   * @param clientName the name reported by the browser, which may contain a client path
   * @return a single file name of at most {@link #MAX_LENGTH} characters ending in
   *         {@code .pdf}, {@code .png}, {@code .jpg} or {@code .jpeg}
   * @throws IllegalArgumentException when the name has no supported extension or contains a
   *         character that cannot be stored safely
   */
  public static String normalize(String clientName) {
    String name = baseName(clientName);
    String extension = extensionOf(name);
    String stem = cleanStem(name.substring(0, name.length() - extension.length() - 1));
    return fit(stem, extension);
  }

  /**
   * Returns the lower-case extension of a supported attachment name.
   *
   * @throws IllegalArgumentException when the name does not end in a supported extension
   */
  public static String extensionOf(String fileName) {
    if (fileName == null) {
      throw new IllegalArgumentException("Choose a PDF, JPG or PNG file.");
    }
    int dot = fileName.lastIndexOf('.');
    String extension = dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    for (int i = 0; i < SUPPORTED_EXTENSIONS.length; i++) {
      if (SUPPORTED_EXTENSIONS[i].equals(extension)) {
        return extension;
      }
    }
    throw new IllegalArgumentException("Use a PDF, JPG or PNG file. The name must end in .pdf, .png, .jpg or .jpeg.");
  }

  private static String baseName(String clientName) {
    if (clientName == null || clientName.isBlank()) {
      throw new IllegalArgumentException("Choose a PDF, JPG or PNG file.");
    }
    int separator = Math.max(clientName.lastIndexOf('/'), clientName.lastIndexOf('\\'));
    String name = clientName.substring(separator + 1).trim();
    if (name.isEmpty()) {
      throw new IllegalArgumentException("Choose a PDF, JPG or PNG file.");
    }
    return Normalizer.normalize(name, Normalizer.Form.NFC);
  }

  private static String cleanStem(String rawStem) {
    StringBuilder stem = new StringBuilder(rawStem.length());
    boolean pendingSpace = false;
    for (int i = 0; i < rawStem.length(); i++) {
      char ch = rawStem.charAt(i);
      if (Character.isISOControl(ch) || Character.getType(ch) == Character.FORMAT || Character.isSurrogate(ch)) {
        continue;
      }
      if (Character.isWhitespace(ch) || Character.isSpaceChar(ch)) {
        pendingSpace = stem.length() > 0;
        continue;
      }
      char folded = fold(ch);
      if (folded == 0) {
        continue;
      }
      if (!isAllowed(folded)) {
        throw new IllegalArgumentException("The file name may not contain '" + folded
            + "'. Use letters, digits, spaces and . _ - ( ) [ ] + & ' , # @ % !");
      }
      if (pendingSpace) {
        stem.append(' ');
        pendingSpace = false;
      }
      stem.append(folded);
    }
    return trimEdges(stem.toString());
  }

  private static String fit(String stem, String extension) {
    int room = MAX_LENGTH - extension.length() - 1;
    if (stem.length() > room) {
      stem = trimEdges(stem.substring(0, room));
    }
    return (stem.isEmpty() ? DEFAULT_STEM : stem) + "." + extension;
  }

  private static String trimEdges(String value) {
    int start = 0;
    int end = value.length();
    while (start < end && (value.charAt(start) == ' ' || value.charAt(start) == '.')) {
      start++;
    }
    while (end > start && (value.charAt(end - 1) == ' ' || value.charAt(end - 1) == '.')) {
      end--;
    }
    return value.substring(start, end);
  }

  private static boolean isAllowed(char ch) {
    return Character.isLetterOrDigit(ch) || ALLOWED_PUNCTUATION.indexOf(ch) >= 0;
  }

  /** Folds typographic variants to plain ASCII; returns 0 when the character should be dropped. */
  private static char fold(char ch) {
    switch (ch) {
      case '\u2010': case '\u2011': case '\u2012': case '\u2013':
      case '\u2014': case '\u2015': case '\u2212':
        return '-';
      case '\u2018': case '\u2019': case '\u201A': case '\u201B': case '\u2032':
        return '\'';
      case '\u201C': case '\u201D': case '\u201E': case '\u201F': case '\u2033':
        return 0;
      case '\u2026':
        return '.';
      default:
        return ch;
    }
  }
}
