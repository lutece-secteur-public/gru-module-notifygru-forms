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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeFile;
import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.service.file.FileServiceException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.service.entrytype.EntryTypeComment;
import fr.paris.lutece.plugins.forms.service.provider.GroupIterationsMarker;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.web.admin.MultiviewFormResponseDetailsJspBean;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.modulenotifygrumappingmanager.business.NotifygruMappingManager;
import fr.paris.lutece.plugins.modulenotifygrumappingmanager.business.NotifygruMappingManagerHome;
import fr.paris.lutece.plugins.workflow.service.provider.ProviderManagerUtil;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.provider.IProvider;
import fr.paris.lutece.plugins.workflowcore.service.provider.InfoMarker;
import fr.paris.lutece.portal.service.file.FileService;
import fr.paris.lutece.portal.service.file.IFileStoreServiceProvider;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.util.file.FileUtil;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class represents a provider for a {@link Forms} object
 *
 */
public class FormsProvider implements IProvider
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog FILE_ERRORS = new RepeatedErrorLog( LOGGER );

    // FIELDS
    private final String _strCustomerEmail;
    private final String _strConnectionId;
    private final String _strCustomerId;
    private final String _strCustomerPhoneNumber;
    private final String _strDemandReference;
    private final String _strDemandTypeId;
    private final String _strProviderId;
    private final String _strProvideDemandeId;
    private final int _nIdFormResponse;
    private final HttpServletRequest _request;

    // PROPERTIES
    private static final String MARK_URL_FO_RESPONSE = "url_fo_forms_response_detail";
    private static final String MARK_CREATION_DATE = "creation_date";
    private static final String MARK_UPDATE_DATE = "update_date";
    private static final String MARK_STATUS = "status";
    private static final String MARK_STATUS_UPDATE_DATE = "update_date_status";
    private static final String MARK_URL_FO_FILES_LINK = "url_fo_forms_files_link";

    // PARAMETERS
    public static final String PARAMETER_VIEW_FORM_RESPONSE_DETAILS = "view_form_response_details";
    public static final String PARAMETER_VIEW_FORM_RESPONSE_DETAILS_FO = "formResponseView";
    public static final String PARAMETER_ID_FORM_RESPONSES = "id_form_response";
    public static final String PARAMETER_ID_FORM_RESPONSES_FO = "id_response";
    public static final String PARAMETER_PAGE_FORM_RESPONSE = "formsResponse";
    private static final String PARAMETER_VIEW_FORM_FILES_LINK_FO = "formFileView";


    /**
     * Constructor
     *
     * @param strProviderManagerId
     *            the provider manager id. Used to retrieve the mapping.
     * @param strProviderId
     *            the provider id. Corresponds to the {@code Forms} id. Used to retrieve the mapping.
     * @param resourceHistory
     *            the resource history. Corresponds to the {@link FormResponse} object containing the data to provide
     * @param request
     *            the request
     */
    public FormsProvider( String strProviderManagerId, String strProviderId, ResourceHistory resourceHistory, HttpServletRequest request )
    {
        // Get the form response from the resourceHistory
        FormResponse formResponse = FormResponseHome.findByPrimaryKey( resourceHistory.getIdResource( ) );
        _nIdFormResponse= formResponse.getId( );

        _strProviderId= strProviderId;
        // Load the mapping manager
        NotifygruMappingManager mapping = NotifygruMappingManagerHome.findByPrimaryKey( ProviderManagerUtil.buildCompleteProviderId( strProviderManagerId, String.valueOf( formResponse.getFormId( ) )) );

        if ( mapping == null )
        {
            throw new AppException(
                    "No mapping found for the form " + formResponse.getFormId( ) + ". Please check the configuration of the module-forms-mappingmanager."  );
        }
        List<FormQuestionResponse> formQuestionresponseList = FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( resourceHistory.getIdResource( )  );

        _strCustomerEmail = getFormResponseStringValue(formQuestionresponseList, mapping.getEmail( ), formResponse );
        _strConnectionId =  getFormResponseStringValue( formQuestionresponseList, mapping.getConnectionId( ), formResponse );
        _strCustomerId = getFormResponseStringValue( formQuestionresponseList, mapping.getCustomerId( ), formResponse );
        _strCustomerPhoneNumber = getFormResponseStringValue( formQuestionresponseList, mapping.getMobilePhoneNumber( ), formResponse );
        _strDemandReference =  getFormResponseStringValue(formQuestionresponseList, mapping.getDemandReference( ), formResponse );
        _strDemandTypeId = mapping.getDemandeTypeId( );
        _strProvideDemandeId= String.valueOf( formResponse.getId( ) );
        _request = request;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideDemandId() {

        return _strProvideDemandeId;
    }
    /**
     * {@inheritDoc}
     */
    @Override
    public String provideDemandTypeId( )
    {
        return _strDemandTypeId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideDemandSubtypeId( )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideDemandReference( )
    {
        return _strDemandReference;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideCustomerConnectionId( )
    {
        return _strConnectionId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideCustomerId( )
    {
        return _strCustomerId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideCustomerEmail( )
    {
        return _strCustomerEmail;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideSmsSender( )
    {
        return AppPropertiesService.getProperty( Constants.PROPERTY_SMS_SENDER_NAME );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String provideCustomerMobilePhone( )
    {
        return _strCustomerPhoneNumber;
    }
    /**
     * Gets the bookmark of a question named after its code, as proposed by the forms provider when the bookmarks use the question codes (code_ followed by
     * the normalized code of the question)
     *
     * @param formQuestionResponse
     *            the response to the question
     * @return the bookmark name
     */
    private static String getQuestionCodeMarker( FormQuestionResponse formQuestionResponse )
    {
        return FormsConstants.MARK_CODE + FileUtil.normalizeFileName( formQuestionResponse.getQuestion( ).getCode( ) );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<InfoMarker> provideMarkerValues( )
    {
        Collection<InfoMarker> result = new ArrayList<>( );

        List<FormQuestionResponse> listFormQuestionResponse = FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( _nIdFormResponse );

        Map<Integer, InfoMarker> markers = new HashMap<>( );
        Map<Integer, InfoMarker> codeMarkers = new HashMap<>( );
        List<InfoMarker> iterativeMarkers = new ArrayList<>();

        if(_strProviderId.startsWith( Constants.ALL_FORMS ) )
        {
            for ( FormQuestionResponse formQuestionResponse : listFormQuestionResponse )
            {
                InfoMarker notifyMarker = markers.computeIfAbsent( formQuestionResponse.getQuestion( ).getId( ),
                        k  -> new InfoMarker( formQuestionResponse.getQuestion( ).getCode() ) );
                String value = getValue( formQuestionResponse );
                setValue( notifyMarker, value );

                InfoMarker iterativeMarker = new InfoMarker(formQuestionResponse.getQuestion( ).getCode() +
                        Constants.MARK_POSITION_ITERATION + formQuestionResponse.getQuestion().getIterationNumber());
                iterativeMarkers.add( iterativeMarker );
                setValue( iterativeMarker, value );

            }
        }else {
            for ( FormQuestionResponse formQuestionResponse : listFormQuestionResponse )
            {
                InfoMarker notifyMarker = markers.computeIfAbsent( formQuestionResponse.getQuestion( ).getId( ),
                        k  -> new InfoMarker( Constants.MARK_POSITION + formQuestionResponse.getQuestion( ).getId( ) ) );
                String value = getValue( formQuestionResponse );
                setValue(  notifyMarker,  value );

                InfoMarker iterativeMarker = new InfoMarker(Constants.MARK_POSITION + formQuestionResponse.getQuestion().getId() +
                        Constants.MARK_POSITION_ITERATION + formQuestionResponse.getQuestion().getIterationNumber());
                iterativeMarkers.add( iterativeMarker );
                setValue( iterativeMarker, value );

                String strCodeMarker = getQuestionCodeMarker( formQuestionResponse );
                InfoMarker codeMarker = codeMarkers.computeIfAbsent( formQuestionResponse.getQuestion( ).getId( ), k -> new InfoMarker( strCodeMarker ) );
                setValue( codeMarker, value );

                InfoMarker iterativeCodeMarker = new InfoMarker( strCodeMarker + Constants.MARK_POSITION_ITERATION
                        + formQuestionResponse.getQuestion( ).getIterationNumber( ) );
                iterativeMarkers.add( iterativeCodeMarker );
                setValue( iterativeCodeMarker, value );
            }
        }
        result.addAll( markers.values( ) );
        result.addAll( codeMarkers.values( ) );
        result.addAll( iterativeMarkers );

        FormResponse formResponse = FormResponseHome.findByPrimaryKey( _nIdFormResponse );

        if ( !_strProviderId.startsWith( Constants.ALL_FORMS ) )
        {
            // every iteration of each iterable group, whatever their number, rendered by forms
            result.addAll( toGroupMarkers(
                    GroupIterationsMarker.getMarkerValues( formResponse.getFormId( ), listFormQuestionResponse, I18nService.getDefaultLocale( ) ) ) );
        }

        InfoMarker notifyMarkerUrl = new InfoMarker( Constants.MARK_URL_ADMIN_RESPONSE );
        notifyMarkerUrl.setValue( getAdminResponseUrl( _request, _nIdFormResponse ) );
        result.add( notifyMarkerUrl );

        InfoMarker notifyMarkerFOUrl = new InfoMarker( MARK_URL_FO_RESPONSE );
        UrlItem urlFO = new UrlItem( AppPathService.getProdUrl( _request ) + AppPathService.getPortalUrl( ) );
        urlFO.addParameter( FormsConstants.PARAMETER_PAGE, PARAMETER_PAGE_FORM_RESPONSE );
        urlFO.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, PARAMETER_VIEW_FORM_RESPONSE_DETAILS_FO );
        urlFO.addParameter( PARAMETER_ID_FORM_RESPONSES_FO, _nIdFormResponse );
        notifyMarkerFOUrl.setValue( urlFO.getUrl( ) );
        result.add( notifyMarkerFOUrl );

        InfoMarker notifyMarkerFOFileUrl = new InfoMarker( MARK_URL_FO_FILES_LINK );
        UrlItem urlFilesLinkFo = new UrlItem( AppPathService.getProdUrl( _request ) + AppPathService.getPortalUrl( ) );
        urlFilesLinkFo.addParameter( FormsConstants.PARAMETER_PAGE, PARAMETER_PAGE_FORM_RESPONSE );
        urlFilesLinkFo.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, PARAMETER_VIEW_FORM_FILES_LINK_FO );
        urlFilesLinkFo.addParameter( PARAMETER_ID_FORM_RESPONSES_FO, _nIdFormResponse );
        notifyMarkerFOFileUrl.setValue( urlFilesLinkFo.getUrl( ) );
        result.add( notifyMarkerFOFileUrl );

        InfoMarker creationDateMarker = new InfoMarker( MARK_CREATION_DATE );
        creationDateMarker.setValue( formResponse.getCreation( ).toString( ) );
        result.add( creationDateMarker );

        InfoMarker updateDateMarker = new InfoMarker( MARK_UPDATE_DATE );
        updateDateMarker.setValue( formResponse.getCreation( ).toString( ) );
        result.add( updateDateMarker );

        InfoMarker statusMarker = new InfoMarker( MARK_STATUS );
        statusMarker.setValue( String.valueOf( formResponse.isPublished( ) ) );
        result.add( statusMarker );

        InfoMarker updateStatusDateMarker = new InfoMarker( MARK_STATUS_UPDATE_DATE );
        updateStatusDateMarker.setValue( formResponse.getUpdateStatus( ).toString( ) );
        result.add( updateStatusDateMarker );

        return result;
    }

    /**
     * Gives the url of a form response in the back office, even when the notification is sent by an action of the front office, which may have another url
     *
     * @param request
     *            the request, null in a daemon
     * @param nIdFormResponse
     *            the id of the form response
     * @return the url
     */
    static String getAdminResponseUrl( HttpServletRequest request, int nIdFormResponse )
    {
        UrlItem url = new UrlItem( AppPathService.getAdminProdUrl( request ) + MultiviewFormResponseDetailsJspBean.CONTROLLER_JSP_NAME_WITH_PATH );
        url.addParameter( FormsConstants.PARAMETER_TARGET_VIEW, Constants.PARAMETER_VIEW_FORM_RESPONSE_DETAILS );
        url.addParameter( Constants.PARAMETER_ID_FORM_RESPONSES, nIdFormResponse );

        return url.getUrl( );
    }

    /**
     * Gives the download url of a file, for the user who receives the notification
     *
     * @param strUrl
     *            the url given by the file store
     * @return the url in the front office
     */
    private String getFrontOfficeFileUrl( String strUrl )
    {
        // the file store of the core writes the url of the current request, which is the one of the back office for an action of the back office
        return toFrontOfficeUrl( strUrl, AppPathService.getBaseUrl( null ), AppPathService.getProdUrl( _request ) );
    }

    /**
     * Gives an url of the site with the url of the front office
     *
     * @param strUrl
     *            the url: complete, or relative to the site
     * @param strCurrentBaseUrl
     *            the url of the site the complete urls start with, empty without request
     * @param strFrontBaseUrl
     *            the url of the front office, ending with a slash
     * @return the url in the front office; an url of another server, for example the one of an external file store, is kept as it is
     */
    static String toFrontOfficeUrl( String strUrl, String strCurrentBaseUrl, String strFrontBaseUrl )
    {
        if ( StringUtils.isBlank( strUrl ) )
        {
            return StringUtils.EMPTY;
        }
        if ( StringUtils.isNotEmpty( strCurrentBaseUrl ) && strUrl.startsWith( strCurrentBaseUrl ) )
        {
            return strFrontBaseUrl + strUrl.substring( strCurrentBaseUrl.length( ) );
        }
        if ( strUrl.matches( "(?i)https?://.*" ) )
        {
            return strUrl;
        }

        return strFrontBaseUrl + ( strUrl.startsWith( "/" ) ? strUrl.substring( 1 ) : strUrl );
    }

    /**
     * Get the value of a formQuestionResponse, as HTML: the responses of the user are escaped, a rich text response
     * (text area with a rich text editor) is kept as the HTML entered, to be sanitized by the notification that renders
     * it.
     *
     * @param formQuestionResponse
     *            the form question response
     * @return the HTML value
     */
    private String getValue(FormQuestionResponse formQuestionResponse) {

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( formQuestionResponse.getQuestion( ).getEntry( ) );
        String value = "";
        if ( entryTypeService instanceof EntryTypeComment )
        {
            Entry entry = formQuestionResponse.getQuestion( ).getEntry( );
            Field fieldFile = entry.getFieldByCode( IEntryTypeService.FIELD_DOWNLOADABLE_FILE );
            if ( fieldFile != null && StringUtils.isNotEmpty( fieldFile.getValue() ) )
            {
                File file = FileHome.findByPrimaryKey( Integer.parseInt( fieldFile.getValue() ) );
                if ( file != null)
                {
                    IFileStoreServiceProvider fileStoreprovider = CDI.current( ).select( FileService.class ).get( ).getFileStoreServiceProvider( file.getOrigin() );
                    Map<String, String> additionnalData = new HashMap<>( );
                    additionnalData.put( FileService.PARAMETER_RESOURCE_ID, String.valueOf( entry.getIdResource( ) ) );
                    additionnalData.put( FileService.PARAMETER_RESOURCE_TYPE, Form.RESOURCE_TYPE );
                    additionnalData.put( FileService.PARAMETER_PROVIDER, fileStoreprovider.getName( ) );

                    value = StringEscapeUtils.escapeHtml4( getFrontOfficeFileUrl( fileStoreprovider.getFileDownloadUrlFO( fieldFile.getValue( ), additionnalData ) ) );
                }
            }
        } else if (entryTypeService instanceof EntryTypeFile) {
            List <Response> responses = formQuestionResponse.getEntryResponse();
            File file = null;
            for (int i = 0; i < responses.size(); i++)
            {
                if (responses.get(i).getFile() != null)
                {
                    file = FileHome.findByPrimaryKey( responses.get(i).getFile().getIdFile( ) );
                    if ( file != null)
                    {
                        String strOrigin = file.getOrigin( );
                        String strFileKey = file.getFileKey( );
                        String strMessage = "The file " + strFileKey + " of the store '" + strOrigin + "' cannot be read: the notification of the form response "
                                + formQuestionResponse.getIdFormResponse( ) + " has no link to it";
                        try {
                            IFileStoreServiceProvider fss = CDI.current( ).select( FileService.class ).get( ).getFileStoreServiceProvider( strOrigin );
                            File storedFile = fss.getFile( strFileKey );
                            if ( storedFile == null )
                            {
                                FILE_ERRORS.warnWithoutException( "missing." + strOrigin, strMessage );
                                continue;
                            }
                            storedFile.setUrl( fss.getFileDownloadUrlFO( storedFile.getFileKey( ) ) );
                            responses.get(i).setFile( storedFile );
                            value += fileToHtml( storedFile.getTitle( ), getFrontOfficeFileUrl( storedFile.getUrl( ) ) );
                            FILE_ERRORS.end( "store." + strOrigin );
                        }
                        catch (FileServiceException e) {
                            FILE_ERRORS.errorWithoutMessages( "store." + strOrigin, strMessage, e );
                        }
                    }
                }
            }
            return value;
        }
        if ( CollectionUtils.isNotEmpty( formQuestionResponse.getEntryResponse( ) ) )
        {
            Entry entry = formQuestionResponse.getQuestion( ).getEntry( );
            Field fieldRichText = entry.getFieldByCode( IEntryTypeService.FIELD_RICHTEXT );
            boolean bRichText = fieldRichText != null && Boolean.parseBoolean( fieldRichText.getValue( ) );
            value = formQuestionResponse.getEntryResponse( ).stream( ).map(
                            response -> entryTypeService.getResponseValueForRecap( entry, null, response, null ) )
                    .filter( StringUtils::isNotEmpty ).map( strResponse -> responseToHtml( strResponse, bRichText ) )
                    .collect( Collectors.joining( ", " ) );
        }
        return value;
    }

    /**
     * Turns the values of the group bookmarks into markers. The HTML is kept as it is: forms has already escaped the titles and the responses.
     *
     * @param mapGroupValues
     *            the HTML of each group, by bookmark name
     * @return the markers, in the order of the map
     */
    static List<InfoMarker> toGroupMarkers( Map<String, String> mapGroupValues )
    {
        List<InfoMarker> listMarker = new ArrayList<>( );
        mapGroupValues.forEach( ( strMarker, strHtml ) -> listMarker.add( new InfoMarker( strMarker, strHtml ) ) );
        return listMarker;
    }

    /**
     * Gives a response of the user as HTML.
     *
     * @param strResponse
     *            the response value
     * @param bRichText
     *            true when the response is rich text (HTML entered with a rich text editor): it is kept as is and
     *            sanitized by the notification that renders it; otherwise it is escaped
     * @return the HTML
     */
    static String responseToHtml( String strResponse, boolean bRichText )
    {
        return bRichText ? strResponse : StringEscapeUtils.escapeHtml4( strResponse );
    }

    /**
     * Gives the line of a file response as HTML: the title, given by the user, and the URL are escaped.
     *
     * @param strTitle
     *            the file title
     * @param strUrl
     *            the download URL
     * @return the HTML line, ended by a new line
     */
    static String fileToHtml( String strTitle, String strUrl )
    {
        return StringEscapeUtils.escapeHtml4( strTitle ) + ": " + StringEscapeUtils.escapeHtml4( strUrl ) + "\n";
    }

    /**
     * Set value in infoMarker. The value of a question marker is HTML: the values of the responses to a repeated
     * question (iterations) are separated by a line break, <code>&lt;br&gt;</code>.
     *
     * @param notifyMarker the InfoMarker
     * @param value the HTML value to set, built from escaped parts
     */
    static void setValue( InfoMarker notifyMarker, String value ) {
        if ( notifyMarker.getValue( ) == null )
        {
            notifyMarker.setValue( value );
        }
        else
        {
            notifyMarker.setValue( notifyMarker.getValue( ) + "<br>" + value );
        }
        LOGGER.debug( "Value added to the infomarker {}", notifyMarker.getMarker( ) );
    }


    /**
     * Get the form response string value with given nIdResponse and given formResponse
     * @param formQuestionresponseList
     * 			The form Question response List
     * @param nIdResponse
     *            The id response
     * @param formResponse
     *            The form response
     * @return the form response String value
     */
    private String getFormResponseStringValue( List<FormQuestionResponse> formQuestionresponseList,  int nIdResponse, FormResponse formResponse )
    {
        List<Response> responseList =formQuestionresponseList.stream( ).filter( response -> response.getQuestion( ).getId( ) == nIdResponse ).findFirst( ).map( FormQuestionResponse::getEntryResponse )
                .orElse( null );

        if ( CollectionUtils.isNotEmpty( responseList ) )
        {
            return responseList.get( 0 ).getToStringValueResponse( );
        }
        LOGGER.debug( "Form response {}: no answer for the mapped question {}", formResponse.getId( ), nIdResponse );
        return StringUtils.EMPTY;
    }

}
