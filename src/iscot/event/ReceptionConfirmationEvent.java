package iscot.event;

import iscot.enums.Areas;

public class ReceptionConfirmationEvent extends Event {
    private Event event;
    private String status;

    public ReceptionConfirmationEvent(Areas area, Event event, String status) {
        super(area);
        this.event = event;
        this.status = status;
    }

    public Event getEvent(){
        return event;
    }

    public String getStatus(){
        return status;
    }

    public void setEvent(Event event){
        this.event = event;
    }

    public void setStatus(String status){
        this.status = status;
    }

    // To String
    @Override
    public String toString() {
        return "ACK - [ " + getDeviceID() + "] - [" + super.toString() +"] - [Status]: " + getStatus() + " - [Event]: " + event;
    }

}
