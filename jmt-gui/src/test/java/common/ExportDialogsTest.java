package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JComboBox;
import javax.swing.JPanel;

import jmt.framework.gui.components.ExportDialogs;

import org.freehep.graphicsbase.util.export.ExportDialog;
import org.freehep.graphicsbase.util.export.ExportFileType;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ExportDialogsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void offersFormatsThatEachWriteAFile() throws Exception {
		ExportDialog dialog = ExportDialogs.create("test");
		List<ExportFileType> types = types(dialog, new ArrayList<ExportFileType>());
		JPanel picture = new JPanel();
		picture.setSize(40, 30);

		List<String> offered = new ArrayList<String>();
		for (ExportFileType type : types) {
			String extension = type.getExtensions()[0].toLowerCase();
			offered.add(extension);
			if (extension.equals("emf") && GraphicsEnvironment.isHeadless()) {
				continue; // FreeHEP's EMF writer asks for the screen size
			}
			File file = folder.newFile("picture" + offered.size() + "." + extension);
			type.exportToFile(file, picture, picture, new Properties(), "test");
			assertTrue(type.getDescription() + " wrote nothing", file.length() > 0);
		}
		// FreeHEP always preselects the second entry, whatever it is
		assertEquals("default format", "eps", offered.get(1));
		for (String needed : new String[] { "png", "jpg", "gif", "bmp", "svg", "pdf", "eps", "ps", "emf" }) {
			assertTrue(needed + " is not offered: " + offered, offered.contains(needed));
		}
	}

	@Test
	public void noScreenBuildsTheBrokenDialogDirectly() throws Exception {
		List<String> direct = new ArrayList<String>();
		try (Stream<Path> files = Files.walk(Paths.get(".."))) {
			for (Path file : files.collect(Collectors.toList())) {
				String name = file.toString().replace('\\', '/');
				if (name.contains("/src/main/java/") && name.endsWith(".java") && !name.endsWith("/ExportDialogs.java")
						&& new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).contains("new ExportDialog(")) {
					direct.add(name);
				}
			}
		}
		assertTrue("use ExportDialogs.create: " + direct, direct.isEmpty());
	}

	private static List<ExportFileType> types(Container parent, List<ExportFileType> found) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JComboBox) {
				JComboBox<?> box = (JComboBox<?>) child;
				for (int i = 0; i < box.getItemCount(); i++) {
					if (box.getItemAt(i) instanceof ExportFileType) {
						found.add((ExportFileType) box.getItemAt(i));
					}
				}
			} else if (child instanceof Container) {
				types((Container) child, found);
			}
		}
		return found;
	}
}
