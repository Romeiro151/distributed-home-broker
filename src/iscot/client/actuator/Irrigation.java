package iscot.client.actuator;

import java.awt.BorderLayout;
import java.io.IOException;
import java.net.UnknownHostException;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import iscot.client.Client;
import iscot.client.gui.IrrigationIcon;
import iscot.enums.Areas;
import iscot.enums.Category;
import iscot.enums.Type;
import iscot.event.AreaIrrigationOrderEvent;
import iscot.event.Event;
import iscot.event.ReceptionConfirmationEvent;

public class Irrigation extends Client{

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

	public Irrigation(String ip, int port, Areas area) throws ClassNotFoundException, IOException{
		super(ip, port, Type.ACTUATOR, area);
	}

	public static void main(String[] args) throws NumberFormatException, UnknownHostException, IOException, InterruptedException, ClassNotFoundException {
		if(args.length!=3) {
			System.err.println("Invalid arguments!");
		}
		else {
			
			Areas area=Areas.valueOf(args[2]);
			
			// TODO connect to server
			Irrigation client = new Irrigation(args[0], Integer.parseInt(args[1]), area);
			
			// TODO register with the server
			client.registerWithServer(Category.IRRIGATION);
			
			JFrame janela = new JFrame("Irrigação em "+area);
			janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

		
			
			// Criar os componentes gráficos
			JPanel painel=new JPanel();
			painel.setLayout(new BorderLayout());
			IrrigationIcon irrig = new IrrigationIcon();
			painel.add(irrig,BorderLayout.CENTER);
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
			irrig.setAtivo(true);

			// TODO: receive and handle messages from server

			// Fase 7
			while(true){
				Object event = client.receiveEvent();
				try{
					if(event instanceof AreaIrrigationOrderEvent && ((AreaIrrigationOrderEvent) event).getType() == Type.DECIDER && ((AreaIrrigationOrderEvent) event).getArea() == client.getArea()){
						Thread.sleep(2000);
						irrig.setAtiva(((AreaIrrigationOrderEvent) event).isActivate());
						irrig.setZona(1);
						logs.append(((AreaIrrigationOrderEvent) event).toString() + "\n");
						ReceptionConfirmationEvent ack = new ReceptionConfirmationEvent(area, (Event) event, "OK");
						ack.setDeviceID(client.getDeviceID());
						client.sendEvent(ack);
					}
				} catch (Exception e){
					ReceptionConfirmationEvent nack = new ReceptionConfirmationEvent(area, (Event) event, "NOK");
					nack.setDeviceID(client.getDeviceID());
					client.sendEvent(nack);
				}
			}
			
			// TODO: for first phase: create an appropriate event hardcoded locally and change the GUI accordingly

			/*
			// TODO: for first phase: create an appropriate event hardcoded locally and change the GUI accordingly

			// Exemplo para desligar
			Thread.sleep(3000);
			AreaIrrigationOrderEvent ordemOff = new AreaIrrigationOrderEvent(area, false);
			System.out.println("Ordem recebida - " + ordemOff);
			irrig.setAtivo(ordemOff.isActivate());

			// Exemplo para ligar
			Thread.sleep(3000);
			AreaIrrigationOrderEvent ordemOn = new AreaIrrigationOrderEvent(area, true);
			System.out.println("Ordem recebida - " + ordemOn);
			irrig.setAtivo(ordemOn.isActivate());
			*/
		}
	}
}