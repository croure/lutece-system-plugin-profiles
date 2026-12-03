/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.profiles.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.profiles.business.Profile;
import fr.paris.lutece.plugins.profiles.business.ProfileHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.attribute.IAttribute;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.user.attribute.AttributeService;
import fr.paris.lutece.util.sql.DAOUtil;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The profiles work when the user attribute of the plugin has been removed in the back office (Users > Attributes)
 */
public class ProfilesServiceTest extends LuteceTestCase
{
    private static final String PROFILE_KEY = "junit_without_attribute";

    @Inject
    private IProfilesService _profilesService;

    private Plugin _plugin;
    private static final String SQL_DETACH = "UPDATE core_attribute SET plugin_name = NULL WHERE id_attribute = ?";
    private static final String SQL_ATTACH = "UPDATE core_attribute SET plugin_name = ? WHERE id_attribute = ?";

    private final List<Integer> _listDetachedAttributes = new ArrayList<>( );

    /**
     * Detaches the attribute of the plugin, as if it had been removed in the back office: the attribute and its fields stay in
     * the database, so that the other tests find them unchanged once it is attached again
     */
    @BeforeEach
    protected void removeTheAttributeOfThePlugin( )
    {
        _plugin = PluginService.getPlugin( ProfilesPlugin.PLUGIN_NAME );

        for ( IAttribute attribute : AttributeService.getInstance( ).getPluginAttributesWithoutFields( ProfilesPlugin.PLUGIN_NAME, Locale.FRENCH ) )
        {
            try ( DAOUtil daoUtil = new DAOUtil( SQL_DETACH ) )
            {
                daoUtil.setInt( 1, attribute.getIdAttribute( ) );
                daoUtil.executeUpdate( );
            }
            _listDetachedAttributes.add( attribute.getIdAttribute( ) );
        }
    }

    @AfterEach
    protected void restoreTheAttributeOfThePlugin( )
    {
        ProfileHome.remove( PROFILE_KEY, _plugin );

        for ( int nIdAttribute : _listDetachedAttributes )
        {
            try ( DAOUtil daoUtil = new DAOUtil( SQL_ATTACH ) )
            {
                daoUtil.setString( 1, ProfilesPlugin.PLUGIN_NAME );
                daoUtil.setInt( 2, nIdAttribute );
                daoUtil.executeUpdate( );
            }
        }
        _listDetachedAttributes.clear( );
    }

    @Test
    public void testCreateAProfileWithoutTheAttributeOfThePlugin( )
    {
        assertTrue( AttributeService.getInstance( ).getPluginAttributesWithoutFields( ProfilesPlugin.PLUGIN_NAME, Locale.FRENCH ).isEmpty( ) );

        Profile profile = new Profile( );
        profile.setKey( PROFILE_KEY );
        profile.setDescription( "description" );

        _profilesService.create( profile, Locale.FRENCH, _plugin );

        assertNotNull( ProfileHome.findByPrimaryKey( PROFILE_KEY, _plugin ) );
    }

    @Test
    public void testUnassignAUserWithoutTheAttributeOfThePlugin( )
    {
        Profile profile = new Profile( );
        profile.setKey( PROFILE_KEY );
        profile.setDescription( "description" );
        _profilesService.create( profile, Locale.FRENCH, _plugin );
        ProfileHome.addUserForProfile( PROFILE_KEY, 1, _plugin );

        _profilesService.doUnassignUserFromProfile( 1, PROFILE_KEY, new AdminUser( ), new MockHttpServletRequest( ), Locale.FRENCH, _plugin );

        assertFalse( ProfileHome.hasUser( PROFILE_KEY, 1, _plugin ) );
    }
}
