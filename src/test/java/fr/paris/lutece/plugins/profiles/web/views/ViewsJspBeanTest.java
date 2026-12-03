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
package fr.paris.lutece.plugins.profiles.web.views;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.profiles.business.Profile;
import fr.paris.lutece.plugins.profiles.business.ProfileHome;
import fr.paris.lutece.plugins.profiles.business.views.View;
import fr.paris.lutece.plugins.profiles.business.views.ViewHome;
import fr.paris.lutece.plugins.profiles.service.ProfilesPlugin;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The screens of a view that does not exist show the list of the views
 */
public class ViewsJspBeanTest extends LuteceTestCase
{
    private static final String ROLE_KEY = "junit_profiles_unknown_view";

    @Inject
    private ViewsJspBean _bean;

    private RBAC _rbac;

    @BeforeEach
    protected void createRole( )
    {
        _rbac = new RBAC( );
        _rbac.setRoleKey( ROLE_KEY );
        _rbac.setResourceTypeKey( View.RESOURCE_TYPE );
        _rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
        _rbac.setPermissionKey( RBAC.WILDCARD_PERMISSIONS_KEY );
        RBACHome.create( _rbac );
    }

    @AfterEach
    protected void removeRole( )
    {
        RBACHome.remove( _rbac.getRBACId( ) );
    }

    private MockHttpServletRequest getUserRequest( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "plugin_name", ProfilesPlugin.PLUGIN_NAME );
        AdminUser user = new AdminUser( );
        user.setRoles( Map.of( ROLE_KEY, new RBACRole( ROLE_KEY, ROLE_KEY ) ) );
        AdminUserUtils.registerAdminUserWithRight( request, user, ViewsJspBean.RIGHT_MANAGE_VIEWS );
        _bean.init( request, ViewsJspBean.RIGHT_MANAGE_VIEWS );

        return request;
    }

    @Test
    public void testScreensOfAnUnknownViewShowTheViewList( ) throws AccessDeniedException
    {
        Map<String, Function<MockHttpServletRequest, String>> mapScreens = new LinkedHashMap<>( );
        mapScreens.put( "getModifyView", _bean::getModifyView );
        mapScreens.put( "getAssignProfilesView", _bean::getAssignProfilesView );
        mapScreens.put( "getManageDashboards", _bean::getManageDashboards );

        for ( Map.Entry<String, Function<MockHttpServletRequest, String>> screen : mapScreens.entrySet( ) )
        {
            // without key, then with a key no view answers
            for ( String strKey : new String [ ] {
                    null, "junit_unknown_view"
            } )
            {
                MockHttpServletRequest request = getUserRequest( );

                if ( strKey != null )
                {
                    request.setParameter( "view_key", strKey );
                }

                String strHtml = screen.getValue( ).apply( request );

                assertTrue( strHtml.contains( "jsp/admin/plugins/profiles/CreateView.jsp" ), screen.getKey( ) + " with key " + strKey );
            }
        }
    }

    @Test
    public void testThePaginatorOfTheProfilesOfAViewKeepsTheView( ) throws AccessDeniedException
    {
        Plugin plugin = PluginService.getPlugin( ProfilesPlugin.PLUGIN_NAME );
        String strViewKey = "junit_paginated_view";
        String [ ] profileKeys = {
                "junit_paginated_profile_1", "junit_paginated_profile_2"
        };
        View view = new View( );
        view.setKey( strViewKey );
        view.setDescription( "description" );
        ViewHome.create( view, plugin );

        try
        {
            for ( String strProfileKey : profileKeys )
            {
                Profile profile = new Profile( );
                profile.setKey( strProfileKey );
                profile.setDescription( "description" );
                ProfileHome.create( profile, plugin );
                ViewHome.addProfileForView( strViewKey, strProfileKey, plugin );
            }

            MockHttpServletRequest request = getUserRequest( );
            request.setParameter( "view_key", strViewKey );
            request.setParameter( "items_per_page", "1" );

            String strHtml = _bean.getAssignProfilesView( request );

            // the links of the paginator open the next pages of this view
            assertTrue( strHtml.contains( "AssignProfilesView.jsp?view_key=" + strViewKey ), strHtml );
            assertFalse( strHtml.contains( "AssignProfilesView.jsp?profile_key=" ), strHtml );
        }
        finally
        {
            ViewHome.removeProfiles( strViewKey, plugin );
            ViewHome.remove( strViewKey, plugin );

            for ( String strProfileKey : profileKeys )
            {
                ProfileHome.remove( strProfileKey, plugin );
            }
        }
    }
}
