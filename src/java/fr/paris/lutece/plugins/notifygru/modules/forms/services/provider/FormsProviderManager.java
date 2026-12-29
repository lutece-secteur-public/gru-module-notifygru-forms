/*
 * Copyright (c) 2002-2021, City of Paris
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
package fr.paris.lutece.plugins.notifygru.modules.forms.services.provider;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.modulenotifygrumappingmanager.business.NotifygruMappingManagerHome;
import fr.paris.lutece.plugins.workflow.service.provider.ProviderManagerUtil;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.service.provider.GenericFormsProvider;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.modulenotifygrumappingmanager.service.IProviderManagerWithMapping;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.action.IActionService;
import fr.paris.lutece.plugins.workflowcore.service.provider.IProvider;
import fr.paris.lutece.plugins.workflowcore.service.provider.InfoMarker;
import fr.paris.lutece.plugins.workflowcore.service.provider.ProviderDescription;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.util.ReferenceList;

/**
 * <p>
 * This class represents a provider manager for {@link Form} objects
 * </p>
 * <p>
 * One provider per {@code Form} object
 * </p>
 *
 */
@ApplicationScoped
@Named( FormsProviderManager.ID )
public class FormsProviderManager implements IProviderManagerWithMapping
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog MAPPING_ERRORS = new RepeatedErrorLog( LOGGER );
	public static final String ID = "notifygru-forms.ProviderService";
    @Inject
    private IActionService _actionService;

    /**
     * Constructor
     */
    public FormsProviderManager( )
    {
    }

    /**
     * {@inheritDoc}
     * <p>
     * Only the providers for forms linked to the current workflow are returned
     * </p>
     */
    @Override
    public Collection<ProviderDescription> getAllProviderDescriptions( ITask task )
    {
        Collection<ProviderDescription> collectionProviderDescriptions = new ArrayList<>( );

        int nIdWorkflow = _actionService.findByPrimaryKey( task.getAction( ).getId( ) ).getWorkflow( ).getId( );
        
        for ( Form form : FormHome.getFormList( ) )
        {
            if ( ( nIdWorkflow == form.getIdWorkflow( ) ) )
            {
                ProviderDescription providerDescription = new ProviderDescription( String.valueOf( form.getId( ) ),
                        getTitlePrefix( ) + form.getTitle( ) );
                collectionProviderDescriptions.add( providerDescription );
            }
        }
        collectionProviderDescriptions.add( new ProviderDescription( Constants.ALL_FORMS + nIdWorkflow ,
                getTitlePrefix( ) + Constants.DESCRIPTION_ALLFORMS_SUFFIX ) );
        
        return collectionProviderDescriptions;
    }
 
    /**
     * {@inheritDoc}
     */
    @Override
    public ProviderDescription getProviderDescription( String strProviderId )
    {
        Collection<InfoMarker> collectionNotifyMarkers = new ArrayList<>( );
        ProviderDescription providerDescription;
        
    	if(strProviderId.startsWith( Constants.ALL_FORMS ) ) 
    	{
    		
    		int nIdWorkflow= Integer.parseInt( strProviderId.substring(1));
    		   providerDescription = new ProviderDescription( strProviderId,
                      getTitlePrefix( ) + Constants.DESCRIPTION_ALLFORMS_SUFFIX );
    		 collectionNotifyMarkers.addAll(getProviderMarkerDescriptions( FormHome.getFormList( ).stream().filter(form -> form.getIdWorkflow() == nIdWorkflow).collect(Collectors.toList()) ));
    		
    	}else {
    		
    		Form form = FormHome.findByPrimaryKey( Integer.parseInt( strProviderId ) );

    		if ( form == null )
    		{
    		    // the form was deleted after the configuration of the task
    		    return null;
    		}

             providerDescription = new ProviderDescription( String.valueOf( form.getId( ) ),
                    getTitlePrefix( ) + form.getTitle( ) );

             collectionNotifyMarkers= GenericFormsProvider.getProviderMarkerDescriptions( form );
        
    	}
    	
    	providerDescription.setMarkerDescriptions( collectionNotifyMarkers );
        return providerDescription;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IProvider createProvider( String strProviderId, ResourceHistory resourceHistory, HttpServletRequest request )
    {
        if ( resourceHistory == null )
        {
            return null;
        }
        FormResponse formResponse = FormResponseHome.findByPrimaryKey( resourceHistory.getIdResource( ) );
        if ( formResponse == null )
        {
            LOGGER.warn( "NotifyGru forms provider: the form response " + resourceHistory.getIdResource( ) + " no longer exists, no notification is sent" );
            return null;
        }
        String strCompleteProviderId = ProviderManagerUtil.buildCompleteProviderId( getId( ), String.valueOf( formResponse.getFormId( ) ) );
        if ( NotifygruMappingManagerHome.findByPrimaryKey( strCompleteProviderId ) == null )
        {
            // configuration error: the workflow action fails and is rolled back, the response keeps its state
            // the core writes the failed action without the messages: the cause is written here, once for the form
            String strError = "No mapping found for the form " + formResponse.getFormId( )
                    + ". Please check the configuration of the module-forms-mappingmanager";
            MAPPING_ERRORS.errorWithoutException( "form." + formResponse.getFormId( ), strError );
            throw new AppException( strError + " (form response " + formResponse.getId( ) + ").", null, false );
        }
        return new FormsProvider( getId( ), strProviderId, resourceHistory, request );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<ProviderDescription> getAllProviderDescriptions( )
    {
        Collection<ProviderDescription> collectionProviderDescriptions = new ArrayList<>( );
        List<Form> listForms = FormHome.getFormList( );

        for ( Form form : listForms )
        {
            ProviderDescription providerDescription = new ProviderDescription( String.valueOf( form.getId( ) ),
                    getTitlePrefix( ) + form.getTitle( ) );
            collectionProviderDescriptions.add( providerDescription );
        }

        return collectionProviderDescriptions;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ReferenceList getMappingPropertiesForProvider( String strProviderId )
    {
         return QuestionHome.getQuestionsReferenceListByForm( Integer.parseInt( strProviderId ) );
    }
    
    /**
     * Get the collection of InfoMarker, for the given form
     * 
     * @param listForm
     *            The form list
     * @return the collection of the notifyMarkers
     */
    private Collection<InfoMarker> getProviderMarkerDescriptions( List<Form> listForm )
    {
        Collection<InfoMarker> collectionNotifyMarkers = new ArrayList<>( );
        List<Question> questionList = new ArrayList<>( );
        
        for(Form form: listForm) {
        	
        	questionList.addAll( QuestionHome.getListQuestionByIdForm( form.getId( ) ));
        }

        for ( Question formQuestion : questionList )
        {
        	if( collectionNotifyMarkers.stream().noneMatch( p -> p.getMarker( ).equals(formQuestion.getCode( )))) {
        		
        		InfoMarker notifyMarker = new InfoMarker( formQuestion.getCode( ));
        		notifyMarker.setDescription( formQuestion.getColumnTitle( ) );
        		collectionNotifyMarkers.add( notifyMarker );
        	}
        }
        InfoMarker notifyMarkerURl = new InfoMarker( Constants.MARK_URL_ADMIN_RESPONSE );
        notifyMarkerURl.setDescription( I18nService.getLocalizedString( Constants.MESSAGE_DESCRIPTION, I18nService.getDefaultLocale( ) ) );
        InfoMarker creationDateMarker = new InfoMarker( Constants.MARK_CREATION_DATE );
        creationDateMarker.setDescription( I18nService.getLocalizedString( Constants.MESSAGE_CREATION_DATE, I18nService.getDefaultLocale( ) ) );
        InfoMarker creationTimeMarker = new InfoMarker( Constants.MARK_CREATION_TIME );
        creationTimeMarker.setDescription( I18nService.getLocalizedString( Constants.MESSAGE_CREATION_TIME, I18nService.getDefaultLocale( ) ) );
        InfoMarker updateDateMarker = new InfoMarker( Constants.MARK_UPDATE_DATE );
        updateDateMarker.setDescription( I18nService.getLocalizedString( Constants.MESSAGE_UPDATE_DATE, I18nService.getDefaultLocale( ) ) );
        InfoMarker updateTimeMarker = new InfoMarker( Constants.MARK_UPDATE_TIME );
        updateTimeMarker.setDescription( I18nService.getLocalizedString( Constants.MESSAGE_UPDATE_TIME, I18nService.getDefaultLocale( ) ) );
        collectionNotifyMarkers.add( notifyMarkerURl );
        collectionNotifyMarkers.add( creationDateMarker );
        collectionNotifyMarkers.add( creationTimeMarker );
        collectionNotifyMarkers.add( updateDateMarker );
        collectionNotifyMarkers.add( updateTimeMarker );
        return collectionNotifyMarkers;
    }

    /**
     * Gets the prefix of the description of a provider, followed by the title of the form
     *
     * @return the localized prefix and its separator
     */
    private static String getTitlePrefix( )
    {
        return I18nService.getLocalizedString( Constants.TITLE_I18NKEY, I18nService.getDefaultLocale( ) ) + Constants.TITLE_SEPARATOR;
    }

    /**
     * {@inheritDoc}
     *
     */
    public String getId( )
    {
        return ID;
    }
}
