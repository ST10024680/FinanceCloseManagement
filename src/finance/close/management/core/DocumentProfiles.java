package finance.close.management.core;

import java.util.Locale;

/**
 * Capture profiles for the financial document register.
 *
 * <p>A draft is captured against one close task or journal - the same items the Evidence tab
 * offers. The department of that item decides which fields the form shows, and the profile decides
 * the coarse {@code financial_document.document_type} that is stored, so the existing
 * {@code ck_fd_type} check constraint and every draft written before this change keep working.</p>
 */
public final class DocumentProfiles {

  public static final String PAYABLE = "PAYABLE";
  public static final String RECEIVABLE = "RECEIVABLE";
  public static final String BANK = "BANK";
  public static final String PAYMENT = "PAYMENT";
  public static final String JOURNAL = "JOURNAL";
  public static final String ASSET = "ASSET";
  public static final String INTERCOMPANY = "INTERCOMPANY";

  private DocumentProfiles() {
  }

  /** @return true when {@code profile} is a capture profile the form can render. */
  public static boolean isValid(String profile) {
    return PAYABLE.equals(profile) || RECEIVABLE.equals(profile) || BANK.equals(profile)
        || PAYMENT.equals(profile) || JOURNAL.equals(profile) || ASSET.equals(profile)
        || INTERCOMPANY.equals(profile);
  }

  /** @return the {@code financial_document.document_type} value that stores this profile. */
  public static String registerType(String profile) {
    if (PAYABLE.equals(profile) || RECEIVABLE.equals(profile)) {
      return "INVOICE";
    }
    if (BANK.equals(profile)) {
      return "BANK";
    }
    if (PAYMENT.equals(profile)) {
      return "PAYMENT";
    }
    if (JOURNAL.equals(profile) || ASSET.equals(profile) || INTERCOMPANY.equals(profile)) {
      return "JOURNAL";
    }
    throw new IllegalArgumentException("Select the task or journal the document supports.");
  }

  /** Profile for a stored register type; used by drafts written before the task picker existed. */
  public static String defaultProfile(String registerType) {
    if ("INVOICE".equals(registerType)) {
      return PAYABLE;
    }
    if ("BANK".equals(registerType)) {
      return BANK;
    }
    if ("PAYMENT".equals(registerType)) {
      return PAYMENT;
    }
    return JOURNAL;
  }

  /**
   * Profile implied by the department of the selected close task.
   *
   * @param department the task department, for example {@code Accounts Payable} or {@code Bank}
   * @param taskName the task name, used to tell payment documents from bank statements
   */
  public static String profileFor(String department, String taskName) {
    String dept = department == null ? "" : department.trim().toLowerCase(Locale.ROOT);
    String name = taskName == null ? "" : taskName.toLowerCase(Locale.ROOT);
    if (dept.startsWith("accounts payable")) {
      return PAYABLE;
    }
    if (dept.startsWith("accounts receivable")) {
      return RECEIVABLE;
    }
    if (dept.startsWith("bank")) {
      return name.contains("payment") ? PAYMENT : BANK;
    }
    if (dept.startsWith("fixed asset")) {
      return ASSET;
    }
    if (dept.startsWith("intercompany")) {
      return INTERCOMPANY;
    }
    return JOURNAL;
  }

  /** Human name of the field set, shown next to the form and in the draft list. */
  public static String label(String profile) {
    if (PAYABLE.equals(profile)) {
      return "Supplier invoice";
    }
    if (RECEIVABLE.equals(profile)) {
      return "Customer invoice or credit note";
    }
    if (BANK.equals(profile)) {
      return "Bank statement";
    }
    if (PAYMENT.equals(profile)) {
      return "Payment receipt";
    }
    if (ASSET.equals(profile)) {
      return "Fixed asset";
    }
    if (INTERCOMPANY.equals(profile)) {
      return "Intercompany document";
    }
    if (JOURNAL.equals(profile)) {
      return "Journal supporting document";
    }
    return "No fields selected";
  }
}
