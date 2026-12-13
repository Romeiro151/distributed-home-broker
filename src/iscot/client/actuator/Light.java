package iscot.client.actuator;

import java.awt.BorderLayout;
import java.io.IOException;
import java.net.UnknownHostException;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import iscot.client.Client;
import iscot.client.gui.LightIcon;
import iscot.enums.Areas;
import iscot.enums.Category;
import iscot.enums.Type;
import iscot.event.AreaLightingOrderEvent;
import iscot.event.Event;
import iscot.event.ReceptionConfirmationEvent;

public class Light extends Client{

	/**
	 * 
	 * @param server address and port
	 * @param roomName: string
	 * @throws IOException 
	 * @throws UnknownHostException 
	 * @throws NumberFormatException 
	 * @throws InterruptedException 
	 * @throws ClassNotFoundException 
	 */

	public Light(String ip, int port, Areas area) throws ClassNotFoundException, IOException{
		super(ip, port, Type.ACTUATOR, area);
	}

	public static void main(String[] args) throws NumberFormatException, UnknownHostException, IOException, InterruptedException, ClassNotFoundException {
		if(args.length!=3) {
			System.err.println("Invalid arguments!");
		}
		else {
			Areas area=Areas.valueOf(args[2]);
			
			// TODO connect to server
			Light client = new Light(args[0], Integer.parseInt(args[1]), area);
			
			// TODO register with the server
			client.registerWithServer(Category.LIGHTING);

			JFrame janela = new JFrame("Luz em "+area);
			janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

		
			
			// Criar os componentes gráficos
			JPanel painel=new JPanel();
			painel.setLayout(new BorderLayout());
			LightIcon light = new LightIcon();
			painel.add(light,BorderLayout.CENTER);
			janela.setContentPane(painel);
			janela.setLocation(600, 400);
			janela.setMinimumSize(janela.getSize());
			janela.pack();
			janela.setVisible(true);
			
			//Janela de logs
			JTextArea logs = new JTextArea(5, 30);
			logs.setEditable(false);
			painel.add(new JScrollPane(logs), BorderLayout.SOUTH);
			
			Thread.sleep(5000);
			light.setAtivo(true);

			// TODO: receive and handle messages from server
			
			while(true){
				Object event = client.receiveEvent();
				try{	
					if(event instanceof AreaLightingOrderEvent){
						AreaLightingOrderEvent levent = ((AreaLightingOrderEvent) event);
						if(levent.getArea() == client.getArea()){
							light.setLigada(levent.isOn());
							light.setIntensidade((int) levent.getIntensity());
							logs.append(levent.toString() + "\n");
							ReceptionConfirmationEvent ack = new ReceptionConfirmationEvent(area, (Event) event, "OK");
							ack.setDeviceID(client.getDeviceID());
							client.sendEvent(ack);
						} 
					}
				} catch (Exception e){
					ReceptionConfirmationEvent nack = new ReceptionConfirmationEvent(area, (Event) event, "NOK");
					nack.setDeviceID(client.getDeviceID());
					client.sendEvent(nack);
				}
			}

			// TODO: for first phase: create an appropriate event hardcoded locally and change the GUI accordingly

			/*
			// Exemplo para desligar
			Thread.sleep(3000);
			AreaLightingOrderEvent ordemOff = new AreaLightingOrderEvent(area, false);
			System.out.println("Ordem recebida - " + ordemOff);
			light.setAtivo(ordemOff.isOn());

			// Exemplo para ligar
			Thread.sleep(3000);
			AreaLightingOrderEvent ordemOn = new AreaLightingOrderEvent(area, true);
			System.out.println("Ordem recebida - " + ordemOn);
			light.setAtivo(ordemOn.isOn());
			*/
		}
	}
}
