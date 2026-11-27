package finance.close.management.core;

import java.sql.*;
import java.util.*;

/** Separate additive document register; does not change the existing close state persistence. */
public final class FinancialDocumentStore {
  private FinancialDocumentStore() {}
  public static final class Document implements java.io.Serializable {
    private final String id, periodId, type, profile, linkedRecordId, linkedRecordLabel, fields, createdBy, createdAt, updatedBy, updatedAt;
    public Document(String id,String periodId,String type,String profile,String linkedRecordId,String linkedRecordLabel,String fields,String createdBy,String createdAt,String updatedBy,String updatedAt){this.id=id;this.periodId=periodId;this.type=type;this.profile=profile;this.linkedRecordId=linkedRecordId;this.linkedRecordLabel=linkedRecordLabel;this.fields=fields;this.createdBy=createdBy;this.createdAt=createdAt;this.updatedBy=updatedBy;this.updatedAt=updatedAt;}
    public String getId(){return id;} public String getPeriodId(){return periodId;} public String getType(){return type;} public String getProfile(){return profile;} public String getLinkedRecordId(){return linkedRecordId;} public String getLinkedRecordLabel(){return linkedRecordLabel;} public String getFields(){return fields;} public String getCreatedBy(){return createdBy;} public String getCreatedAt(){return createdAt;} public String getUpdatedBy(){return updatedBy;} public String getUpdatedAt(){return updatedAt;}
  }
  public static List<Document> list(String periodId){
    try(Connection c=CloseService.openDocumentConnection();PreparedStatement q=c.prepareStatement("SELECT id,period_id,document_type,profile,linked_record_id,linked_record_label,fields_text,created_by,CAST(created_at AS CHAR),updated_by,CAST(updated_at AS CHAR) FROM financial_document WHERE period_id=? ORDER BY updated_at DESC,id")){
      q.setString(1,periodId);try(ResultSet r=q.executeQuery()){List<Document> out=new ArrayList<>();while(r.next())out.add(new Document(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8),r.getString(9),r.getString(10),r.getString(11)));return out;}
    }catch(SQLException e){throw new IllegalStateException("Financial Documents database is unavailable. Apply database/financial_documents_phase4.sql first. "+e.getMessage(),e);}
  }
  /** Legacy keys: drafts written before phase 4 kept the task link inside the field text. */
  public static final String PROFILE_KEY="docProfile", LINK_ID_KEY="docRecordId", LINK_LABEL_KEY="docRecordLabel";
  public static String save(String periodId,String profile,String linkedRecordId,String linkedRecordLabel,Map<String,String> fields,String editId,String actor){
    if(!DocumentProfiles.isValid(profile))throw new IllegalArgumentException("Select the task or journal the document supports.");
    if(periodId==null||periodId.isBlank())throw new IllegalArgumentException("Select a financial period.");
    if(fields==null||fields.values().stream().allMatch(v->v==null||v.isBlank()))throw new IllegalArgumentException("Enter at least one field before saving a draft.");
    String type=DocumentProfiles.registerType(profile);
    String linkId=linkedRecordId==null||linkedRecordId.isBlank()?null:linkedRecordId.trim();
    String linkLabel=linkId==null?null:(linkedRecordLabel==null||linkedRecordLabel.isBlank()?linkId:linkedRecordLabel.trim());
    if(linkLabel!=null&&linkLabel.length()>255)linkLabel=linkLabel.substring(0,255);
    Properties props=new Properties();for(Map.Entry<String,String> e:fields.entrySet())if(e.getKey()!=null&&e.getKey().matches("[A-Za-z][A-Za-z0-9]*")&&e.getValue()!=null)props.setProperty(e.getKey(),e.getValue().trim());
    StringWriterWithNoThrow encoded=new StringWriterWithNoThrow();try{props.store(encoded,"financial document draft");}catch(java.io.IOException e){throw new IllegalStateException(e);}
    String id=editId==null?UUID.randomUUID().toString():editId;
    try(Connection c=CloseService.openDocumentConnection()){
      c.setAutoCommit(false);
      try{
        if(editId==null){try(PreparedStatement q=c.prepareStatement("INSERT INTO financial_document(id,period_id,document_type,profile,linked_record_id,linked_record_label,fields_text,created_by,updated_by) VALUES(?,?,?,?,?,?,?,?,?)")){q.setString(1,id);q.setString(2,periodId);q.setString(3,type);q.setString(4,profile);q.setString(5,linkId);q.setString(6,linkLabel);q.setString(7,encoded.toString());q.setString(8,actor);q.setString(9,actor);q.executeUpdate();}}
        else {try(PreparedStatement q=c.prepareStatement("UPDATE financial_document SET document_type=?,profile=?,linked_record_id=?,linked_record_label=?,fields_text=?,updated_by=?,updated_at=CURRENT_TIMESTAMP(3) WHERE id=? AND period_id=?")){q.setString(1,type);q.setString(2,profile);q.setString(3,linkId);q.setString(4,linkLabel);q.setString(5,encoded.toString());q.setString(6,actor);q.setString(7,id);q.setString(8,periodId);if(q.executeUpdate()!=1)throw new IllegalArgumentException("Draft not found in the selected period.");}}
        try(PreparedStatement q=c.prepareStatement("INSERT INTO financial_document_audit(id,document_id,period_id,actor,action) VALUES(?,?,?,?,?)")){q.setString(1,UUID.randomUUID().toString());q.setString(2,id);q.setString(3,periodId);q.setString(4,actor);q.setString(5,editId==null?"DRAFT_CREATED":"DRAFT_UPDATED");q.executeUpdate();}
        c.commit();return id;
      }catch(Exception e){c.rollback();if(e instanceof RuntimeException)throw (RuntimeException)e;throw new IllegalStateException(e);}
    }catch(SQLException e){throw new IllegalStateException("Could not save document draft. Apply database/financial_documents_phase4.sql first. "+e.getMessage(),e);}
  }
  /** Kept for callers that only know the register type; the profile is then the type's default. */
  public static String save(String periodId,String type,Map<String,String> fields,String editId,String actor){
    return save(periodId,DocumentProfiles.defaultProfile(type),null,null,fields,editId,actor);
  }
  /** @return the capture profile stored with a draft, falling back to the register type. */
  public static String profile(Map<String,String> stored,String registerType){
    String profile=stored==null?null:stored.get(PROFILE_KEY);
    return DocumentProfiles.isValid(profile)?profile:DocumentProfiles.defaultProfile(registerType);
  }
  /** Legacy key first (drafts written before phase 4), then the column, then the type default. */
  public static String profile(Map<String,String> stored,Document document){
    String legacy=stored==null?null:stored.get(PROFILE_KEY);
    if(DocumentProfiles.isValid(legacy))return legacy;
    if(document!=null&&DocumentProfiles.isValid(document.getProfile()))return document.getProfile();
    return DocumentProfiles.defaultProfile(document==null?null:document.getType());
  }
  public static String linkedRecordId(Map<String,String> stored,Document document){
    if(document!=null&&document.getLinkedRecordId()!=null&&!document.getLinkedRecordId().isBlank())return document.getLinkedRecordId();
    return stored==null?null:stored.get(LINK_ID_KEY);
  }
  public static String linkedRecordLabel(Map<String,String> stored,Document document){
    if(document!=null&&document.getLinkedRecordLabel()!=null&&!document.getLinkedRecordLabel().isBlank())return document.getLinkedRecordLabel();
    return stored==null?null:stored.get(LINK_LABEL_KEY);
  }
  public static final class DocumentFile implements java.io.Serializable {
    private final String id,documentId,filename,mediaType,uploadedBy,uploadedAt;
    private final long size;
    public DocumentFile(String id,String documentId,String filename,String mediaType,long size,String uploadedBy,String uploadedAt){this.id=id;this.documentId=documentId;this.filename=filename;this.mediaType=mediaType;this.size=size;this.uploadedBy=uploadedBy;this.uploadedAt=uploadedAt;}
    public String getId(){return id;} public String getDocumentId(){return documentId;} public String getFilename(){return filename;} public String getMediaType(){return mediaType;} public long getSize(){return size;} public String getUploadedBy(){return uploadedBy;} public String getUploadedAt(){return uploadedAt;}
  }
  public static List<DocumentFile> files(String periodId,String documentId){
    if(periodId==null||documentId==null)return Collections.emptyList();
    try(Connection c=CloseService.openDocumentConnection();PreparedStatement q=c.prepareStatement("SELECT f.id,f.document_id,f.filename,f.media_type,OCTET_LENGTH(f.file_data),f.uploaded_by,CAST(f.uploaded_at AS CHAR) FROM financial_document_file f JOIN financial_document d ON d.id=f.document_id WHERE d.period_id=? AND d.id=? ORDER BY f.uploaded_at DESC,f.id")){
      q.setString(1,periodId);q.setString(2,documentId);try(ResultSet r=q.executeQuery()){List<DocumentFile> out=new ArrayList<>();while(r.next())out.add(new DocumentFile(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getLong(5),r.getString(6),r.getString(7)));return out;}
    }catch(SQLException e){throw new IllegalStateException("Unable to list financial document files. Apply database/financial_documents_phase3.sql. "+e.getMessage(),e);}
  }
  /** @return the file name the server stored, which is also the name offered on download. */
  public static String upload(String periodId,String documentId,String filename,String mediaType,byte[] data,String actor){
    String storedName=validateUpload(filename,mediaType,data);
    String mediaTypeStored=detectMediaType(data);
    try(Connection c=CloseService.openDocumentConnection()){
      c.setAutoCommit(false);
      try{
        try(PreparedStatement q=c.prepareStatement("SELECT id FROM financial_document WHERE id=? AND period_id=? FOR UPDATE")){q.setString(1,documentId);q.setString(2,periodId);try(ResultSet r=q.executeQuery()){if(!r.next())throw new IllegalArgumentException("Save the draft in the selected period before uploading.");}}
        try(PreparedStatement q=c.prepareStatement("INSERT INTO financial_document_file(id,document_id,filename,media_type,file_data,uploaded_by) VALUES(?,?,?,?,?,?)")){q.setString(1,UUID.randomUUID().toString());q.setString(2,documentId);q.setString(3,storedName);q.setString(4,mediaTypeStored);q.setBytes(5,data);q.setString(6,actor);q.executeUpdate();}
        try(PreparedStatement q=c.prepareStatement("INSERT INTO financial_document_audit(id,document_id,period_id,actor,action) VALUES(?,?,?,?,?)")){q.setString(1,UUID.randomUUID().toString());q.setString(2,documentId);q.setString(3,periodId);q.setString(4,actor);q.setString(5,"FILE_UPLOADED");q.executeUpdate();}
        c.commit();
      }catch(Exception e){c.rollback();if(e instanceof RuntimeException)throw (RuntimeException)e;throw new IllegalStateException(e);}
    }catch(SQLException e){throw new IllegalStateException("Unable to upload file. Apply database/financial_documents_phase3.sql. "+e.getMessage(),e);}
    return storedName;
  }
  /** Shared validation for both initial queued attachments and edits. No database writes. */
  public static String validateUpload(String filename,String mediaType,byte[] data){
    if(data==null||data.length==0||data.length>2*1024*1024)throw new IllegalArgumentException("File must be between 1 byte and 2 MB.");
    // The browser name and content type are hints only. The server decides what is stored, because
    // the name has to fit financial_document_file.filename (VARCHAR(180)) and the media type has to
    // match the bytes rather than the extension.
    String storedName=DocumentFileNames.normalize(filename);
    String mediaTypeStored=detectMediaType(data);
    if(mediaTypeStored==null)throw new IllegalArgumentException("File contents do not match the PDF or image format.");
    String declaredType=declaredMediaType(mediaType);
    if(declaredType!=null&&!declaredType.equals(mediaTypeStored))throw new IllegalArgumentException("The file contents are "+formatName(mediaTypeStored)+" but the browser reported "+mediaType+".");
    if(!matchesExtension(storedName,mediaTypeStored))throw new IllegalArgumentException("The file name does not match its "+formatName(mediaTypeStored)+" contents.");
    return storedName;
  }
  /** Reads the format from the bytes; the extension and the browser type are never trusted. */
  private static String detectMediaType(byte[] data){
    if(data.length>=5&&data[0]=='%'&&data[1]=='P'&&data[2]=='D'&&data[3]=='F'&&data[4]=='-')return "application/pdf";
    if(data.length>=8&&(data[0]&255)==137&&data[1]=='P'&&data[2]=='N'&&data[3]=='G')return "image/png";
    if(data.length>=3&&(data[0]&255)==255&&(data[1]&255)==216&&(data[2]&255)==255)return "image/jpeg";
    return null;
  }
  /** Browser spellings of the same format are accepted; anything else must match the bytes. */
  private static String declaredMediaType(String mediaType){
    if(mediaType==null)return null;
    String type=mediaType.trim().toLowerCase(Locale.ROOT);
    if(type.isEmpty()||"application/octet-stream".equals(type))return null;
    if("application/x-pdf".equals(type))return "application/pdf";
    if("image/x-png".equals(type))return "image/png";
    if("image/jpg".equals(type)||"image/pjpeg".equals(type))return "image/jpeg";
    return type;
  }
  private static boolean matchesExtension(String fileName,String mediaType){
    String extension=DocumentFileNames.extensionOf(fileName);
    if("application/pdf".equals(mediaType))return "pdf".equals(extension);
    if("image/png".equals(mediaType))return "png".equals(extension);
    return "jpg".equals(extension)||"jpeg".equals(extension);
  }
  private static String formatName(String mediaType){
    if("application/pdf".equals(mediaType))return "a PDF";
    if("image/png".equals(mediaType))return "a PNG image";
    return "a JPG image";
  }
  public static byte[] download(String periodId,String documentId,String fileId){
    try(Connection c=CloseService.openDocumentConnection();PreparedStatement q=c.prepareStatement("SELECT f.file_data FROM financial_document_file f JOIN financial_document d ON d.id=f.document_id WHERE f.id=? AND d.id=? AND d.period_id=?")){
      q.setString(1,fileId);q.setString(2,documentId);q.setString(3,periodId);try(ResultSet r=q.executeQuery()){if(!r.next())throw new IllegalArgumentException("File not found in selected period.");return r.getBytes(1);}
    }catch(SQLException e){throw new IllegalStateException("Unable to download document. "+e.getMessage(),e);}
  }
  public static Map<String,String> decode(String text){Properties p=new Properties();try{p.load(new java.io.StringReader(text));}catch(java.io.IOException e){throw new IllegalStateException(e);}Map<String,String> out=new HashMap<>();for(String key:p.stringPropertyNames())out.put(key,p.getProperty(key));return out;}
  private static final class StringWriterWithNoThrow extends java.io.StringWriter {}
}
