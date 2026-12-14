package iscot.client.decider;

import java.io.IOException;

import iscot.client.Client;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.event.AreaTemperatureOrderEvent;
import iscot.event.HumiditySensorEvent;
import iscot.event.TemperatureSensorEvent;

public class AirConditioningDecider extends Client{

    public AirConditioningDecider(String ip, int port, Areas area) throws ClassNotFoundException, IOException{
		super(ip, port, Type.DECIDER, area);
	}

    public static void main(String[] args) throws NumberFormatException, InterruptedException, ClassNotFoundException, IOException {
        if (args.length != 3){
            System.err.println("Invalid arguments!");
        }
        else {
            Areas area=Areas.valueOf(args[2]);
			
            // connect to server
			AirConditioningDecider client = new AirConditioningDecider(args[0], Integer.parseInt(args[1]), area);

            // register with the server
            client.registerWithServer();
            

            AirConditioningMode modoTemperatura = null; // null = ainda sem leitura de temperatura
            boolean humidadeAlta = false;

            while(true){
				Object event = client.receiveEvent();

                if(event instanceof TemperatureSensorEvent t && t.getArea() == area){
                    double v = t.getValue();
                    if(v >= 30){
                        modoTemperatura = AirConditioningMode.Frio;
                    } 
                    else if(v < 16){
                        modoTemperatura = AirConditioningMode.Aquecimento;
                    } 
                    else {
                        modoTemperatura = AirConditioningMode.Desligado;
                    }
                } 
                else if(event instanceof HumiditySensorEvent h && h.getArea() == area){
                    humidadeAlta = h.getValue() > 60;
                } 
                else {
                    continue;
                }

                AirConditioningMode modo;
                if(modoTemperatura == AirConditioningMode.Frio || modoTemperatura == AirConditioningMode.Aquecimento){
                    modo = modoTemperatura;                  // a temperatura tem prioridade
                }
                else if(humidadeAlta){
                    modo = AirConditioningMode.Ventilacao;   // só ventila se não aquece nem arrefece
                } 
                else {
                    modo = modoTemperatura;                  // Desligado, Ventilacao ou null
                }

                if (modo != null){
                    client.sendEvent(new AreaTemperatureOrderEvent(area, modo));
                }
			}
        }
    }
}
