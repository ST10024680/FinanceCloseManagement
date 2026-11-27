import finance.close.management.core.DocumentProfiles;
import java.util.HashSet;
import java.util.Set;

/** Pure checks for the department-driven capture profiles of the financial document register. */
public class DocumentProfilesTest {
  static int checks;
  static void ok(boolean value){checks++;if(!value)throw new AssertionError("Profile check "+checks);}
  static void same(String expected,String actual){checks++;if(!expected.equals(actual))throw new AssertionError("Profile check "+checks+": expected '"+expected+"' but was '"+actual+"'");}
  static void rejected(String profile){checks++;try{DocumentProfiles.registerType(profile);}catch(IllegalArgumentException expected){return;}throw new AssertionError("Profile check "+checks+": accepted '"+profile+"'");}

  public static void main(String[] args){
    // Every department of the close-task list maps to the field set it needs.
    same(DocumentProfiles.PAYABLE,DocumentProfiles.profileFor("Accounts Payable","Outstanding invoices"));
    same(DocumentProfiles.PAYABLE,DocumentProfiles.profileFor("Accounts Payable","Supplier statement reconciliation"));
    same(DocumentProfiles.RECEIVABLE,DocumentProfiles.profileFor("Accounts Receivable","Customer ageing"));
    same(DocumentProfiles.RECEIVABLE,DocumentProfiles.profileFor("Accounts Receivable","Credit notes"));
    same(DocumentProfiles.BANK,DocumentProfiles.profileFor("Bank","Bank reconciliation"));
    same(DocumentProfiles.PAYMENT,DocumentProfiles.profileFor("Bank","Outstanding payments"));
    same(DocumentProfiles.PAYMENT,DocumentProfiles.profileFor("Bank","Payment cut-off review"));
    same(DocumentProfiles.ASSET,DocumentProfiles.profileFor("Fixed Assets","Depreciation"));
    same(DocumentProfiles.INTERCOMPANY,DocumentProfiles.profileFor("Intercompany","Intercompany balances"));
    same(DocumentProfiles.JOURNAL,DocumentProfiles.profileFor("General Ledger","Accruals"));
    // Unknown or missing departments still get a usable journal form.
    same(DocumentProfiles.JOURNAL,DocumentProfiles.profileFor(null,null));
    same(DocumentProfiles.JOURNAL,DocumentProfiles.profileFor("Some new department","Anything"));
    same(DocumentProfiles.BANK,DocumentProfiles.profileFor("  bank  ","bank charges"));
    // The stored register type stays inside the values the schema permits.
    Set<String> allowed=new HashSet<>(Set.of("INVOICE","BANK","PAYMENT","JOURNAL"));
    String[] profiles={DocumentProfiles.PAYABLE,DocumentProfiles.RECEIVABLE,DocumentProfiles.BANK,DocumentProfiles.PAYMENT,DocumentProfiles.JOURNAL,DocumentProfiles.ASSET,DocumentProfiles.INTERCOMPANY};
    for(String profile:profiles){
      ok(DocumentProfiles.isValid(profile));
      ok(allowed.contains(DocumentProfiles.registerType(profile)));
      ok(!DocumentProfiles.label(profile).isBlank());
    }
    same("INVOICE",DocumentProfiles.registerType(DocumentProfiles.PAYABLE));
    same("INVOICE",DocumentProfiles.registerType(DocumentProfiles.RECEIVABLE));
    same("BANK",DocumentProfiles.registerType(DocumentProfiles.BANK));
    same("PAYMENT",DocumentProfiles.registerType(DocumentProfiles.PAYMENT));
    same("JOURNAL",DocumentProfiles.registerType(DocumentProfiles.JOURNAL));
    same("JOURNAL",DocumentProfiles.registerType(DocumentProfiles.ASSET));
    same("JOURNAL",DocumentProfiles.registerType(DocumentProfiles.INTERCOMPANY));
    // Drafts written before the task picker keep a sensible form.
    same(DocumentProfiles.PAYABLE,DocumentProfiles.defaultProfile("INVOICE"));
    same(DocumentProfiles.BANK,DocumentProfiles.defaultProfile("BANK"));
    same(DocumentProfiles.PAYMENT,DocumentProfiles.defaultProfile("PAYMENT"));
    same(DocumentProfiles.JOURNAL,DocumentProfiles.defaultProfile("JOURNAL"));
    same(DocumentProfiles.JOURNAL,DocumentProfiles.defaultProfile(null));
    // Unknown values are refused rather than stored.
    ok(!DocumentProfiles.isValid("INVOICE"));
    ok(!DocumentProfiles.isValid(null));
    rejected("INVOICE");
    rejected(null);
    // Each field set is named differently, so the form and the list stay distinguishable.
    Set<String> labels=new HashSet<>();
    for(String profile:profiles)ok(labels.add(DocumentProfiles.label(profile)));
    System.out.println("PASS: "+checks+" capture-profile checks");
  }
}
