package iscot.client.actuator;

import java.awt.BorderLayout;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import iscot.client.Client;
import iscot.client.gui.VentilatorIcon;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.event.AreaVentilationOrderEvent;
import iscot.event.Event;
import iscot.event.ReceptionConfirmationEvent;

public class Ventilator extends Client{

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

	public Ventilator(String ip, int port, Areas area) throws ClassNotFoundException, IOException{
		super(ip, port, Type.ACTUATOR, area);
	}

	public static void main(String[] args) throws NumberFormatException, UnknownHostException, IOException, InterruptedException, ClassNotFoundException {
		if(args.length!=3) {
			System.err.println("Invalid arguments!");
		}
		else {
			Areas area=Areas.valueOf(args[2]);
			
			// TODO connect to server
			Ventilator client = new Ventilator(args[0], Integer.parseInt(args[1]), area);
			
			// TODO register with the server
			client.registerWithServer();

			JFrame janela = new JFrame("Ventilador em "+area);
			janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

		
			
			// Criar os componentes gráficos
			JPanel painel=new JPanel();
			painel.setLayout(new BorderLayout());
			VentilatorIcon ventilator = new VentilatorIcon();
			painel.add(ventilator,BorderLayout.CENTER);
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
			ventilator.setAtivo(true);

			// TODO: receive and handle messages from server

			while(true){
				Object event = client.receiveEvent();
				try{	
					if(event instanceof AreaVentilationOrderEvent){
						AreaVentilationOrderEvent vevent = (AreaVentilationOrderEvent) event;
						if(vevent.getArea().equals(client.getArea())){
							ventilator.setAtivo(vevent.isActivate());
							client.registarAcao(vevent.isActivate() ? "Ventilator Ligado" : "Ventilator Desligado");
							
							List<String> historico = client.getHistoricoAcoes();
							logs.append(historico.get(historico.size() - 1) + "\n");
							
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
		}
	}
}
