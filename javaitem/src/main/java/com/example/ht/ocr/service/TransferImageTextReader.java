package com.example.ht.ocr.service;
import java.util.Collections;
import java.util.List;
public interface TransferImageTextReader {
 String recognize(String imageUrl);
 default ImageResult inspect(String imageUrl) {return new ImageResult(recognize(imageUrl),false,Collections.emptyList());}
 class ImageResult {
  private final String text; private final boolean hitContact; private final List<String> qrData; private final boolean fromCache;
  public ImageResult(String text,boolean hitContact,List<String> qrData){this(text,hitContact,qrData,false);}
  public ImageResult(String text,boolean hitContact,List<String> qrData,boolean fromCache){this.text=text;this.hitContact=hitContact;this.qrData=qrData;this.fromCache=fromCache;}
  public boolean isFromCache(){return fromCache;}
  public String getText(){return text;} public boolean isHitContact(){return hitContact;} public List<String> getQrData(){return qrData;}
 }
}
