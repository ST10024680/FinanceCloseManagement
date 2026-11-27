import finance.close.management.core.DocumentFileNames;

/** Pure checks for the server-side file-name policy used by the phase-3 document attachments. */
public class DocumentFileNamesTest {
  static int checks;
  static void ok(boolean value){checks++;if(!value)throw new AssertionError("File-name check "+checks);}
  static void same(String expected,String actual){checks++;if(!expected.equals(actual))throw new AssertionError("File-name check "+checks+": expected '"+expected+"' but was '"+actual+"'");}
  static void rejected(String raw){checks++;try{DocumentFileNames.normalize(raw);}catch(IllegalArgumentException expected){return;}throw new AssertionError("File-name check "+checks+": accepted '"+raw+"'");}
  static String repeated(char ch,int length){StringBuilder out=new StringBuilder(length);for(int i=0;i<length;i++)out.append(ch);return out.toString();}

  public static void main(String[] args){
    // Ordinary names survive untouched.
    same("Statement.pdf",DocumentFileNames.normalize("Statement.pdf"));
    same("Cash flow_Q1-2026.jpg",DocumentFileNames.normalize("Cash flow_Q1-2026.jpg"));
    same("Invoice 2026.09.pdf",DocumentFileNames.normalize("Invoice 2026.09.pdf"));
    same("September's close, final.pdf",DocumentFileNames.normalize("September's close, final.pdf"));
    same("Report [v2] (signed).png",DocumentFileNames.normalize("Report [v2] (signed).png"));
    // The browser path is removed, so an upload keeps its name only.
    same("Statement.pdf",DocumentFileNames.normalize("C:\\fakepath\\Statement.pdf"));
    same("Statement.pdf",DocumentFileNames.normalize("/tmp/ivy/Statement.pdf"));
    same("evil.pdf",DocumentFileNames.normalize("..\\..\\evil.pdf"));
    same("evil.pdf",DocumentFileNames.normalize("../../evil.pdf"));
    // Whitespace and edges are normalised.
    same("Statement.pdf",DocumentFileNames.normalize("  Statement.pdf  "));
    same("Statement.pdf",DocumentFileNames.normalize("Statement .pdf"));
    same("Monthly Invoice (final) v2.pdf",DocumentFileNames.normalize("Monthly   Invoice (final) v2.pdf"));
    same("document.pdf",DocumentFileNames.normalize(" .pdf"));
    // The extension is lower-case and must be one of the three supported formats.
    same("Statement.pdf",DocumentFileNames.normalize("Statement.PDF"));
    same("Photo.jpeg",DocumentFileNames.normalize("Photo.JPEG"));
    // Typographic characters are folded instead of rejected.
    same("Invoice - September.pdf",DocumentFileNames.normalize("Invoice \u2013 September.pdf"));
    same("September's close.pdf",DocumentFileNames.normalize("September\u2019s close.pdf"));
    // Letters outside ASCII are stored as they are; invisible controls are dropped.
    same("St\u00e5le Kvittering.pdf",DocumentFileNames.normalize("St\u00e5le Kvittering.pdf"));
    same("statement.pdf",DocumentFileNames.normalize("stat\u0000ement.pdf"));
    same("document.pdf",DocumentFileNames.normalize("\uD83D\uDE00.pdf"));
    // A name without a usable stem still gets a stable one.
    same("document.pdf",DocumentFileNames.normalize(".pdf"));
    same("document.pdf",DocumentFileNames.normalize("...pdf"));
    // The complete name - extension included - fits the VARCHAR(180) column.
    int maxLength=DocumentFileNames.MAX_LENGTH;
    ok(maxLength==180);
    String truncated=DocumentFileNames.normalize(repeated('a',184)+".pdf");
    ok(truncated.length()==180);
    ok(truncated.endsWith(".pdf"));
    ok(truncated.equals(repeated('a',176)+".pdf"));
    ok(truncated.equals(DocumentFileNames.normalize(truncated)));
    same(repeated('a',120)+".pdf",DocumentFileNames.normalize(repeated('a',120)+".pdf"));
    same(repeated('a',175)+".jpeg",DocumentFileNames.normalize(repeated('a',176)+".jpeg"));
    ok(DocumentFileNames.normalize(repeated('a',184)+" (copy).pdf").endsWith(".pdf"));
    ok(DocumentFileNames.normalize(repeated('a',184)+" (copy).pdf").length()<=DocumentFileNames.MAX_LENGTH);
    // Truncation never leaves a trailing space or dot before the extension.
    ok(!DocumentFileNames.normalize(repeated('a',175)+" rest.pdf").contains(" .pdf"));
    // Unsupported or unsafe names are refused.
    rejected("Statement.exe");
    rejected("Statement");
    rejected("Statement.pdf.exe");
    rejected("in<voice.pdf");
    rejected("in\"voice.pdf");
    rejected("in:voice.pdf");
    rejected("in?voice.pdf");
    rejected("in*voice.pdf");
    rejected("in|voice.pdf");
    rejected("");
    rejected("   ");
    rejected("/tmp/");
    rejected(null);
    System.out.println("PASS: "+checks+" file-name checks");
  }
}
