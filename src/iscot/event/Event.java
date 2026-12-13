package iscot.event;

import iscot.enums.Areas;
import iscot.enums.Category;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneId;

public abstract class Event implements Serializable {
    private final Areas area;
    private final LocalDateTime timestamp;
    private String deviceID;
    
    // Contrutor da classe mãe Event
    public Event(Areas area) {
        this.area = area;
        this.timestamp = LocalDateTime.now(ZoneId.systemDefault());
    }
    
    // Getter o enum Areas
    public Areas getArea() {
        return area;
    }

    //Getter da timestamp
    public LocalDateTime getTimestamp(){
        return timestamp;
    }

    public String getDeviceID(){
        return deviceID;
    }

    public void setDeviceID(String deviceID){
        this.deviceID = deviceID;
    }

    public Category getCategory(){
        return null;
    }

    //To String
    @Override
    public String toString(){
        return timestamp.toLocalTime() +" - Area: " + area + (deviceID != null ? " [" + deviceID + "]" : "");
    }
}
