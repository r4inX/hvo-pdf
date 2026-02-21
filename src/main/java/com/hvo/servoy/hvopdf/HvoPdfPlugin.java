package com.hvo.servoy.hvopdf;

import com.servoy.j2db.plugins.IClientPlugin;
import com.servoy.j2db.plugins.IClientPluginAccess;
import com.servoy.j2db.plugins.IIconProvider;
import com.servoy.j2db.plugins.PluginException;
import com.servoy.j2db.scripting.IScriptable;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import java.beans.PropertyChangeEvent;
import java.net.URL;
import java.util.Properties;

/**
 * Servoy Plugin-Einstiegspunkt.
 *
 * getName() → "hvopdf"  →  in Servoy-Scripts erreichbar als: plugins.hvopdf
 *
 * Servoy ruft getScriptObject() auf, um die eigentliche API bereitzustellen.
 * Die API-Methoden sind in HvoPdfProvider implementiert.
 */
public class HvoPdfPlugin implements IClientPlugin, IIconProvider {

    private HvoPdfProvider provider;

    /**
     * Dieser Name erscheint in Servoy als plugins.<name>
     * → plugins.hvopdf.convertToPdfA3(...)
     */
    @Override
    public String getName() {
        return "hvopdf";
    }

    /**
     * Gibt die Klasse zurück, die die eigentlichen JavaScript-Methoden enthält.
     * Servoy ruft diese einmal auf und cached das Objekt.
     */
    @Override
    public IScriptable getScriptObject() {
        if (provider == null) {
            provider = new HvoPdfProvider();
        }
        return provider;
    }

    @Override
    public Icon getImage() {
        URL url = getIconUrl();
        return url != null ? new ImageIcon(url) : null;
    }

    @Override
    public URL getIconUrl() {
        return this.getClass().getResource("images/hvopdf.png");
    }

    @Override
    public void initialize(IClientPluginAccess access) throws PluginException {
        // nichts zu initialisieren
    }

    @Override
    public Properties getProperties() {
        return null;
    }

    @Override
    public void load() throws PluginException {
        // nichts zu laden
    }

    @Override
    public void unload() throws PluginException {
        provider = null;
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {
        // nicht verwendet
    }
}
