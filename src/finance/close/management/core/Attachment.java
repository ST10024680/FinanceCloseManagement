package finance.close.management.core;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Attachment implements Serializable {
  private static final long serialVersionUID = 1L;
  private String id;
  private String recordId;
  private String filename;
  private String mediaType;
  private String uploadedBy;
  private String uploadedAt;
  private String base64;
  public String getId() { return id; }
  public void setId(String value) { id = value; }
  public String getRecordId() { return recordId; }
  public void setRecordId(String value) { recordId = value; }
  public String getFilename() { return filename; }
  public void setFilename(String value) { filename = value; }
  public String getMediaType() { return mediaType; }
  public void setMediaType(String value) { mediaType = value; }
  public String getUploadedBy() { return uploadedBy; }
  public void setUploadedBy(String value) { uploadedBy = value; }
  public String getUploadedAt() { return uploadedAt; }
  public void setUploadedAt(String value) { uploadedAt = value; }
  public String getBase64() { return base64; }
  public void setBase64(String value) { base64 = value; }
}
