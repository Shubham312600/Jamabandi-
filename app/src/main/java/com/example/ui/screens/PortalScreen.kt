package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.RecordType
import com.example.data.portal.PortalSection
import com.example.data.portal.PortalUrlPolicy
import com.example.i18n.AppStrings
import com.example.ui.PortalLoadCommand
import kotlinx.coroutines.delay
import kotlin.math.abs

data class PortalBrowserSnapshot(
    val currentUrl: String = PortalSection.HOME.defaultUrl,
    val pageTitle: String = "Jamabandi Haryana",
    val canGoBack: Boolean = false,
    val isLoading: Boolean = true,
    val hasLoadError: Boolean = false,
    val hasSuccessfulLoad: Boolean = false,
    val hasPopupOpen: Boolean = false
)

private sealed interface PortalJsDialog {
    data class Alert(val message: String, val result: JsResult) : PortalJsDialog
    data class Confirm(val message: String, val result: JsResult) : PortalJsDialog
    data class Prompt(val message: String, val defaultValue: String, val result: JsPromptResult) : PortalJsDialog
}

/**
 * Safe, zero-bridge in-page searchable <select> picker overlay injected ONLY into allowlisted
 * HTTPS jamabandi.nic.in pages. Fixes Android WebView's native single-row/dark popup bug on
 * massive ASP.NET dropdowns (e.g., 13,800+ Khasra numbers) while preserving standard DOM
 * input/change events so ASP.NET __doPostBack works natively without reading cookies or secrets.
 */
internal val PORTAL_SELECT_PICKER_JS: String = """
(function(){
  if(window.__jbSelectPickerReady)return;
  window.__jbSelectPickerReady=true;
  var CHUNK=150;
  var touchStartX=0,touchStartY=0,touchMoved=false;
  var cleanupActive=null;
  var bypassSelect=null;
  function isPlaceholderOpt(opt){
    if(!opt)return true;
    var v=(opt.value||'').trim().toLowerCase();
    var t=(opt.text||'').replace(/\s+/g,' ').trim().toLowerCase();
    if(!v||v==='-1'||v==='0'||v==='00'||v==='--'||v==='select')return true;
    return t.indexOf('--select')===0||t.indexOf('-- select')===0||t.indexOf('select ')===0||t.indexOf('please select')===0||t.indexOf('choose ')===0||t==='select'||t==='--';
  }
  function getLabel(sel){
    if(!sel)return 'Select Option';
    if(sel.id){
      var esc=sel.id.replace(/\\/g,'\\\\').replace(/"/g,'\\"');
      var lb=document.querySelector('label[for="'+esc+'"]');
      if(lb&&lb.textContent&&lb.textContent.trim())return lb.textContent.trim();
    }
    var row=sel.closest&&sel.closest('tr,div.form-group,div.row');
    if(row){
      var l=row.querySelector('label,th,span[id*="lbl" i]');
      if(l&&l.textContent&&l.textContent.trim().length<=60){
        return l.textContent.replace(/[:*\s]+$/,'').trim();
      }
    }
    var raw=(sel.getAttribute('aria-label')||sel.name||'Select Option').split('$').pop().split('_').pop().replace(/^ddl/,'');
    return raw.replace(/([a-z])([A-Z])/g,'$1 $2').trim()||'Select Option';
  }
  function getMissingParents(sel){
    var missing=[];
    try{
      var scope=(sel&&sel.form)||document;
      var all=scope.querySelectorAll('select');
      for(var i=0;i<all.length;i++){
        var s=all[i];
        if(s===sel)break;
        if(s.disabled)continue;
        var st=window.getComputedStyle?window.getComputedStyle(s):null;
        if(st&&(st.display==='none'||st.visibility==='hidden'))continue;
        var lbl=getLabel(s);
        if(/lang|भाषा/i.test(lbl+' '+(s.name||'')+' '+(s.id||'')))continue;
        var cur=s.options&&s.selectedIndex>=0?s.options[s.selectedIndex]:null;
        if(isPlaceholderOpt(cur)){missing.push(lbl);}
      }
      var radioNames={};
      var radios=scope.querySelectorAll('input[type="radio"]');
      for(var r=0;r<radios.length;r++){
        var rn=radios[r].name;
        if(!rn||radioNames[rn])continue;
        var rst=window.getComputedStyle?window.getComputedStyle(radios[r]):null;
        if(rst&&(rst.display==='none'||rst.visibility==='hidden'))continue;
        radioNames[rn]=true;
        var group=scope.querySelectorAll('input[type="radio"]');
        var anyChecked=false;
        for(var g=0;g<group.length;g++){
          if(group[g].name===rn&&group[g].checked){anyChecked=true;break;}
        }
        if(!anyChecked){missing.push('Search By');}
      }
    }catch(e){}
    return missing;
  }
  function isAsyncBusy(){
    try{
      if(window.Sys&&Sys.WebForms&&Sys.WebForms.PageRequestManager){
        var prm=Sys.WebForms.PageRequestManager.getInstance();
        return !!(prm&&prm.get_isInAsyncPostBack&&prm.get_isInAsyncPostBack());
      }
    }catch(e){}
    return false;
  }
  function closeOverlay(){
    if(cleanupActive){try{cleanupActive();}catch(e){}cleanupActive=null;}
    var ex=document.getElementById('__jb_sel_overlay');
    if(ex&&ex.parentNode)ex.parentNode.removeChild(ex);
  }
  function openPicker(initialSel){
    closeOverlay();
    var selId=initialSel.id||'';
    var selName=initialSel.name||'';
    var initialLabel=getLabel(initialSel);
    function getLiveSelect(){
      if(initialSel&&initialSel.isConnected)return initialSel;
      if(selId){
        var byId=document.getElementById(selId);
        if(byId&&byId.tagName==='SELECT')return byId;
      }
      if(selName){
        var byName=document.getElementsByName(selName);
        if(byName&&byName.length&&byName[0].tagName==='SELECT')return byName[0];
      }
      if(initialLabel){
        var allSels=document.querySelectorAll('select');
        for(var li=0;li<allSels.length;li++){
          if(getLabel(allSels[li])===initialLabel)return allSels[li];
        }
      }
      return initialSel;
    }
    try{
      var fs=getLiveSelect();
      if(fs&&typeof fs.focus==='function'){fs.focus({preventScroll:true});}
    }catch(e){}
    function readItems(sel){
      var opts=sel&&sel.options;
      if(!opts||!opts.length)return [];
      var out=[];
      for(var i=0;i<opts.length;i++){
        out.push({i:i,t:(opts[i].text||'').replace(/\s+/g,' ').trim(),v:opts[i].value,d:!!opts[i].disabled});
      }
      return out;
    }
    var overlay=document.createElement('div');
    overlay.id='__jb_sel_overlay';
    overlay.setAttribute('data-jb-select-overlay','1');
    overlay.style.cssText='position:fixed;inset:0;z-index:2147483647;background:rgba(6,29,69,0.62);display:flex;align-items:flex-end;justify-content:center;padding:10px;box-sizing:border-box;font-family:system-ui,-apple-system,sans-serif;color-scheme:light;';
    var sheet=document.createElement('div');
    sheet.style.cssText='width:100%;max-width:540px;max-height:82vh;background:#ffffff;color:#111827;border-radius:16px;box-shadow:0 18px 48px rgba(0,0,0,0.4);display:flex;flex-direction:column;overflow:hidden;border:1px solid #d1d5db;';
    var hdr=document.createElement('div');
    hdr.style.cssText='display:flex;align-items:center;justify-content:space-between;gap:8px;padding:14px 16px;background:#f3f6f4;border-bottom:1px solid #e5e7eb;';
    var titleWrap=document.createElement('div');
    titleWrap.style.cssText='min-width:0;flex:1;';
    var ttl=document.createElement('div');
    ttl.textContent=getLabel(initialSel);
    ttl.style.cssText='font-size:15px;font-weight:700;color:#145a32;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;';
    var sub=document.createElement('div');
    sub.style.cssText='font-size:12px;color:#4b5563;margin-top:2px;';
    titleWrap.appendChild(ttl);titleWrap.appendChild(sub);
    var actions=document.createElement('div');
    actions.style.cssText='display:flex;align-items:center;gap:6px;flex-shrink:0;';
    var refreshBtn=document.createElement('button');
    refreshBtn.type='button';refreshBtn.textContent='Refresh';
    refreshBtn.style.cssText='padding:7px 10px;border-radius:8px;border:1px solid #145a32;background:#f0fdf4;color:#145a32;font-size:12px;font-weight:700;cursor:pointer;';
    var closeBtn=document.createElement('button');
    closeBtn.type='button';closeBtn.textContent='Close';
    closeBtn.style.cssText='padding:7px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#ffffff;color:#111827;font-size:13px;font-weight:600;cursor:pointer;';
    closeBtn.onclick=closeOverlay;
    actions.appendChild(refreshBtn);actions.appendChild(closeBtn);
    hdr.appendChild(titleWrap);hdr.appendChild(actions);
    sheet.appendChild(hdr);
    var sw=document.createElement('div');
    sw.style.cssText='display:none;padding:10px 14px;border-bottom:1px solid #e5e7eb;background:#ffffff;';
    var search=document.createElement('input');
    search.type='search';
    search.setAttribute('autocomplete','off');
    search.setAttribute('autocorrect','off');
    search.setAttribute('autocapitalize','off');
    search.setAttribute('spellcheck','false');
    search.style.cssText='width:100%;box-sizing:border-box;padding:11px 12px;border:1.5px solid #145a32;border-radius:10px;font-size:15px;background:#ffffff;color:#111827;outline:none;';
    sw.appendChild(search);sheet.appendChild(sw);
    var list=document.createElement('div');
    list.style.cssText='flex:1;overflow-y:auto;-webkit-overflow-scrolling:touch;overscroll-behavior:contain;padding:6px 8px;background:#ffffff;';
    sheet.appendChild(list);overlay.appendChild(sheet);
    var items=readItems(getLiveSelect());
    var filtered=items,shown=0,lastSig='';
    function computeSig(arr,selIdx){
      if(!arr.length)return '0|'+selIdx+'|'+isAsyncBusy();
      var second=arr.length>1?arr[1].v:'';
      return arr.length+'|'+selIdx+'|'+arr[0].v+'|'+arr[0].t+'|'+second+'|'+arr[arr.length-1].v+'|'+isAsyncBusy();
    }
    function syncSearchVisibility(){
      if(items.length>8){
        sw.style.display='block';
        search.placeholder='Search '+items.length+' options...';
      }else{
        sw.style.display='none';
      }
    }
    function render(reset){
      var live=getLiveSelect();
      if(reset){list.innerHTML='';shown=0;}
      var q=(items.length>8&&search)?(search.value||'').trim().toLowerCase():'';
      if(reset){
        filtered=q?items.filter(function(it){return it.t.toLowerCase().indexOf(q)!==-1;}):items;
      }
      var end=Math.min(shown+CHUNK,filtered.length);
      var frag=document.createDocumentFragment();
      var oldMore=list.querySelector('[data-jb-more]');
      if(oldMore&&oldMore.parentNode)oldMore.parentNode.removeChild(oldMore);
      for(var k=shown;k<end;k++){
        var it=filtered[k];
        var row=document.createElement('button');
        row.type='button';row.disabled=it.d;
        var active=live.selectedIndex===it.i;
        row.style.cssText='width:100%;display:flex;align-items:center;justify-content:space-between;gap:10px;text-align:left;padding:12px 12px;margin:2px 0;border-radius:10px;border:1px solid '+(active?'#145a32':'#eef2f0')+';background:'+(active?'#e8f5ee':'#ffffff')+';color:'+(it.d?'#9ca3af':'#111827')+';font-size:15px;font-weight:'+(active?'700':'400')+';cursor:pointer;';
        var sp=document.createElement('span');
        sp.textContent=it.t||it.v;
        sp.style.cssText='flex:1;word-break:break-word;';
        row.appendChild(sp);
        if(active){
          var mk=document.createElement('span');
          mk.textContent='\u2713';
          mk.style.cssText='color:#145a32;font-weight:800;';
          row.appendChild(mk);
        }
        (function(idx,val){
          row.onclick=function(){
            var target=getLiveSelect();
            var prev=target.selectedIndex;
            var prevVal=target.value;
            closeOverlay();
            try{if(typeof target.focus==='function')target.focus({preventScroll:true});}catch(e){}
            target.selectedIndex=idx;
            target.value=val;
            try{
              if(prev>=0&&prev<target.options.length&&prev!==idx){
                target.options[prev].removeAttribute('selected');
                target.options[prev].selected=false;
              }
              if(idx>=0&&idx<target.options.length){
                target.options[idx].setAttribute('selected','selected');
                target.options[idx].selected=true;
              }
            }catch(e){}
            var changed=(prev!==idx)||(prevVal!==val);
            if(changed){
              try{target.dispatchEvent(new Event('input',{bubbles:true,cancelable:true}));}catch(e){}
              try{target.dispatchEvent(new Event('change',{bubbles:true,cancelable:true}));}catch(e){}
            }else{
              try{if(typeof target.blur==='function')target.blur();}catch(e){}
            }
          };
        })(it.i,it.v);
        frag.appendChild(row);
      }
      shown=end;
      if(filtered.length===0){
        var em=document.createElement('div');
        em.textContent=q?'No matching options found.':'No options loaded yet.';
        em.style.cssText='padding:24px 12px;text-align:center;color:#6b7280;font-size:14px;';
        frag.appendChild(em);
      }else if(shown<filtered.length){
        var more=document.createElement('button');
        more.type='button';
        more.setAttribute('data-jb-more','1');
        more.textContent='Show more ('+(filtered.length-shown)+' remaining)';
        more.style.cssText='width:100%;padding:12px;margin:6px 0;border-radius:10px;border:1px solid #145a32;background:#f0fdf4;color:#145a32;font-size:14px;font-weight:700;cursor:pointer;';
        more.onclick=function(){render(false);};
        frag.appendChild(more);
      }
      if(!q&&items.length<=1){
        var info=document.createElement('div');
        info.style.cssText='margin:8px 2px 4px;padding:12px;border-radius:10px;border:1px solid #cbd5e1;background:#f8fafc;color:#334155;font-size:13px;line-height:1.45;';
        var busy=isAsyncBusy();
        var missing=getMissingParents(live);
        var msg=document.createElement('div');
        if(busy){
          msg.textContent='Loading options from jamabandi.nic.in\u2026 Please wait.';
        }else if(missing.length){
          msg.textContent='Only the placeholder option is loaded because '+missing.join(', ')+' is not selected yet. Select that field first, then tap Refresh.';
        }else{
          msg.textContent='Only the placeholder option is currently loaded in the page DOM. Check that the preceding field (such as Murabba / Search By) has finished updating, wait a moment, or tap Refresh.';
        }
        info.appendChild(msg);
        var natBtn=document.createElement('button');
        natBtn.type='button';
        natBtn.textContent='Try Default Browser Picker';
        natBtn.style.cssText='margin-top:8px;padding:7px 12px;border-radius:8px;border:1px solid #145a32;background:#ffffff;color:#145a32;font-size:12px;font-weight:700;cursor:pointer;';
        natBtn.onclick=function(){
          var t=getLiveSelect();
          bypassSelect=t;
          setTimeout(function(){if(bypassSelect===t)bypassSelect=null;},2500);
          closeOverlay();
          try{if(t&&typeof t.focus==='function')t.focus();}catch(e){}
          var opened=false;
          try{if(t&&typeof t.showPicker==='function'){t.showPicker();opened=true;}}catch(e){}
          if(!opened){
            try{if(t&&typeof t.click==='function')t.click();}catch(e){}
          }
        };
        info.appendChild(natBtn);
        frag.appendChild(info);
      }
      list.appendChild(frag);
      var optWord=items.length===1?'option':'options';
      sub.textContent=q
        ?(filtered.length+' matching of '+items.length+' '+optWord)
        :(isAsyncBusy()?'Loading from portal\u2026 ('+items.length+' '+optWord+')':(items.length+' '+optWord+(shown<filtered.length?' (showing '+shown+')':'')));
    }
    function refreshOptions(force){
      var live=getLiveSelect();
      var next=readItems(live);
      var sig=computeSig(next,live?live.selectedIndex:-1);
      if(!force&&sig===lastSig)return;
      lastSig=sig;
      items=next;
      ttl.textContent=getLabel(live);
      syncSearchVisibility();
      render(true);
    }
    refreshBtn.onclick=function(){refreshOptions(true);};
    syncSearchVisibility();
    lastSig=computeSig(items,getLiveSelect()?getLiveSelect().selectedIndex:-1);
    render(true);
    var dt=null;
    search.addEventListener('input',function(){
      clearTimeout(dt);
      dt=setTimeout(function(){render(true);},80);
    });
    var observer=null,mutDt=null;
    try{
      var liveNow=getLiveSelect();
      var observeRoot=(liveNow&&liveNow.form)||document.body||liveNow;
      if(window.MutationObserver&&observeRoot){
        observer=new MutationObserver(function(muts){
          var relevant=false;
          for(var mi=0;mi<muts.length;mi++){
            var mt=muts[mi].target;
            if(mt&&overlay.contains&&overlay.contains(mt))continue;
            relevant=true;break;
          }
          if(!relevant)return;
          clearTimeout(mutDt);
          mutDt=setTimeout(function(){refreshOptions(false);},120);
        });
        observer.observe(observeRoot,{childList:true,subtree:true,attributes:true,attributeFilter:['disabled','selected']});
      }
    }catch(e){}
    var prmHandler=null,prmRef=null,prmEndTimerA=null,prmEndTimerB=null;
    try{
      if(window.Sys&&Sys.WebForms&&Sys.WebForms.PageRequestManager){
        prmRef=Sys.WebForms.PageRequestManager.getInstance();
        if(prmRef&&prmRef.add_endRequest){
          prmHandler=function(){
            clearTimeout(prmEndTimerA);
            clearTimeout(prmEndTimerB);
            prmEndTimerA=setTimeout(function(){refreshOptions(true);},60);
            prmEndTimerB=setTimeout(function(){refreshOptions(true);},350);
          };
          prmRef.add_endRequest(prmHandler);
        }
      }
    }catch(e){}
    var pollCount=0;
    var pollTimer=setInterval(function(){
      pollCount++;
      if(pollCount>60){clearInterval(pollTimer);return;}
      if(items.length<=1||isAsyncBusy()){refreshOptions(false);}else{clearInterval(pollTimer);}
    },300);
    cleanupActive=function(){
      clearTimeout(dt);
      clearTimeout(mutDt);
      clearTimeout(prmEndTimerA);
      clearTimeout(prmEndTimerB);
      clearInterval(pollTimer);
      if(observer){try{observer.disconnect();}catch(e){}}
      if(prmRef&&prmHandler&&prmRef.remove_endRequest){try{prmRef.remove_endRequest(prmHandler);}catch(e){}}
    };
    overlay.addEventListener('click',function(ev){if(ev.target===overlay)closeOverlay();});
    document.body.appendChild(overlay);
    if(items.length>8){setTimeout(function(){try{search.focus();}catch(e){}},60);}
  }
  function shouldIntercept(sel){
    if(!sel||sel===bypassSelect)return false;
    return sel.tagName==='SELECT'&&!sel.multiple&&!sel.disabled&&sel.options&&sel.options.length>0&&(sel.size||0)<=1;
  }
  document.addEventListener('touchstart',function(ev){
    if(ev.touches&&ev.touches.length===1){
      touchStartX=ev.touches[0].clientX;touchStartY=ev.touches[0].clientY;touchMoved=false;
    }
  },{passive:true,capture:true});
  document.addEventListener('touchmove',function(ev){
    if(ev.touches&&ev.touches.length===1){
      var dx=Math.abs(ev.touches[0].clientX-touchStartX);
      var dy=Math.abs(ev.touches[0].clientY-touchStartY);
      if(dx>10||dy>10)touchMoved=true;
    }
  },{passive:true,capture:true});
  document.addEventListener('mousedown',function(ev){
    if(ev.isTrusted===false)return;
    var sel=ev.target&&ev.target.closest?ev.target.closest('select'):null;
    if(shouldIntercept(sel)){ev.preventDefault();}
  },true);
  document.addEventListener('click',function(ev){
    if(ev.isTrusted===false)return;
    if(touchMoved){touchMoved=false;return;}
    var sel=ev.target&&ev.target.closest?ev.target.closest('select'):null;
    if(shouldIntercept(sel)){
      ev.preventDefault();
      ev.stopPropagation();
      openPicker(sel);
    }
  },true);
  document.addEventListener('keydown',function(ev){
    if(ev.isTrusted===false)return;
    if(ev.key==='Escape'){closeOverlay();return;}
    var sel=ev.target&&ev.target.closest?ev.target.closest('select'):null;
    if(shouldIntercept(sel)&&(ev.key==='Enter'||ev.key===' ')){
      ev.preventDefault();
      openPicker(sel);
    }
  },true);
  var JB_HOSTS=['jamabandi.nic.in','www.jamabandi.nic.in','haris.jamabandi.nic.in','halris.jamabandi.nic.in'];
  function upgradeOfficialImages(){
    try{
      var imgs=document.querySelectorAll('img,input[type="image"]');
      for(var i=0;i<imgs.length;i++){
        var img=imgs[i];
        var cur=img.getAttribute('src')||'';
        if(/^http:\/\//i.test(cur)){
          try{
            var u=new URL(cur);
            var h=u.hostname.toLowerCase().replace(/\.$/,'');
            if(!u.username&&!u.password&&(!u.port||u.port==='80')&&JB_HOSTS.indexOf(h)!==-1){
              u.protocol='https:';u.port='';
              img.setAttribute('src',u.toString());
            }
          }catch(e){}
        }else if(img.tagName==='IMG'&&img.complete&&img.naturalWidth===0&&!img.__jbCapRetried){
          var meta=((img.id||'')+' '+cur+' '+(img.alt||'')+' '+(img.className||'')).toLowerCase();
          if(meta.indexOf('captcha')!==-1||meta.indexOf('cimage')!==-1||meta.indexOf('verify')!==-1||meta.indexOf('secimg')!==-1||meta.indexOf('capimg')!==-1||meta.indexOf('.ashx')!==-1||meta.indexOf('captchaimage')!==-1){
            img.__jbCapRetried=true;
            if(cur){
              var sep=cur.indexOf('?')!==-1?'&':'?';
              img.src=cur+sep+'_jbRetry='+Date.now();
            }
          }
        }
      }
    }catch(e){}
  }
  upgradeOfficialImages();
  window.addEventListener('load',upgradeOfficialImages);
  try{
    if(window.Sys&&Sys.WebForms&&Sys.WebForms.PageRequestManager){
      var capPrm=Sys.WebForms.PageRequestManager.getInstance();
      if(capPrm&&capPrm.add_endRequest&&!window.__jbCapPrmReady){
        window.__jbCapPrmReady=true;
        capPrm.add_endRequest(function(){setTimeout(upgradeOfficialImages,180);});
      }
    }
  }catch(e){}
})();
""".trimIndent()

private fun installPortalSelectPicker(view: WebView, url: String?) {
    if (!url.isNullOrBlank() && PortalUrlPolicy.isAllowedPortalUrl(url)) {
        runCatching { view.evaluateJavascript(PORTAL_SELECT_PICKER_JS, null) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalScreen(
    webView: WebView,
    strings: AppStrings,
    portalCommand: PortalLoadCommand,
    reloadNonce: Long,
    desktopViewport: Boolean,
    isPortalVisible: Boolean,
    lastLoadedRequestId: Long,
    popupCloseNonce: Long,
    onMarkRequestHandled: (Long) -> Unit,
    onBrowserStateChanged: (PortalBrowserSnapshot) -> Unit,
    onActiveWebViewChanged: (WebView) -> Unit,
    onPortalDownload: (
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        section: PortalSection
    ) -> Unit,
    onOpenExternal: (String) -> Unit,
    isCapturingPdf: Boolean = false,
    onDownloadNakalPdf: (WebView, String, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var currentUrl by remember { mutableStateOf(webView.url ?: portalCommand.url) }
    var pageTitle by remember { mutableStateOf(webView.title?.takeIf { it.isNotBlank() } ?: "Jamabandi Haryana") }
    var loadProgress by remember { mutableIntStateOf(if (webView.url != null) webView.progress else 0) }
    var isLoading by remember { mutableStateOf(webView.url == null || webView.progress < 100) }
    var hasLoadError by remember { mutableStateOf(false) }
    var loadErrorDetail by remember { mutableStateOf<String?>(null) }
    var hasSuccessfulLoad by remember { mutableStateOf(webView.url != null && webView.progress == 100) }
    var showBrandedLoading by remember { mutableStateOf(webView.url == null || webView.progress < 80) }
    var canGoBack by remember { mutableStateOf(webView.canGoBack()) }
    var isDeviceOnline by remember { mutableStateOf(isNetworkCurrentlyAvailable(context)) }
    var viewAttached by remember { mutableStateOf(false) }

    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var popupUrl by remember { mutableStateOf("") }
    var popupTitle by remember { mutableStateOf("Nakal Report") }
    var popupProgress by remember { mutableIntStateOf(0) }
    var popupLoading by remember { mutableStateOf(false) }
    var mainPullProgress by remember { mutableFloatStateOf(0f) }
    var popupPullProgress by remember { mutableFloatStateOf(0f) }
    var activeJsDialog by remember { mutableStateOf<PortalJsDialog?>(null) }
    var blockedDestination by remember { mutableStateOf<Pair<String, String>?>(null) }

    val closePopup: () -> Unit = {
        val closing = popupWebView
        popupWebView = null
        popupUrl = ""
        popupTitle = "Nakal Report"
        popupProgress = 0
        popupLoading = false
        popupPullProgress = 0f
        closing?.let { pv ->
            runCatching {
                pv.stopLoading()
                (pv.parent as? ViewGroup)?.removeView(pv)
                pv.destroy()
            }
        }
        onActiveWebViewChanged(webView)
    }

    LaunchedEffect(popupCloseNonce) {
        if (popupCloseNonce > 0L && popupWebView != null) {
            val pv = popupWebView
            if (pv != null && pv.canGoBack()) {
                pv.goBack()
            } else {
                closePopup()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJsDialog?.let { dlg ->
                runCatching {
                    when (dlg) {
                        is PortalJsDialog.Alert -> dlg.result.cancel()
                        is PortalJsDialog.Confirm -> dlg.result.cancel()
                        is PortalJsDialog.Prompt -> dlg.result.cancel()
                    }
                }
            }
            activeJsDialog = null
            popupWebView?.let { pv ->
                runCatching {
                    pv.stopLoading()
                    (pv.parent as? ViewGroup)?.removeView(pv)
                    pv.destroy()
                }
            }
            popupWebView = null
        }
    }

    LaunchedEffect(popupWebView) {
        onActiveWebViewChanged(popupWebView ?: webView)
    }

    LaunchedEffect(currentUrl, pageTitle, canGoBack, isLoading, hasLoadError, hasSuccessfulLoad, popupWebView, popupUrl, popupTitle, popupLoading) {
        val activePopup = popupWebView
        onBrowserStateChanged(
            PortalBrowserSnapshot(
                currentUrl = if (activePopup != null && popupUrl.isNotBlank()) popupUrl else currentUrl,
                pageTitle = if (activePopup != null && popupTitle.isNotBlank()) popupTitle else pageTitle,
                canGoBack = canGoBack || activePopup != null,
                isLoading = if (activePopup != null) popupLoading else isLoading,
                hasLoadError = if (activePopup != null) false else hasLoadError,
                hasSuccessfulLoad = hasSuccessfulLoad || activePopup != null,
                hasPopupOpen = activePopup != null
            )
        )
    }

    // Safety cap so slow sub-resources never keep the branded loading overlay up forever
    LaunchedEffect(showBrandedLoading) {
        if (showBrandedLoading) {
            delay(5_500L)
            showBrandedLoading = false
        }
    }

    // Trigger branded reloading screen cleanly on explicit reload/session refresh
    LaunchedEffect(reloadNonce) {
        if (reloadNonce > 0L) {
            hasLoadError = false
            loadErrorDetail = null
            isLoading = true
            loadProgress = 10
            showBrandedLoading = true
        }
    }

    // Observe active network availability truthfully without blocking loaded pages
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        isDeviceOnline = isNetworkCurrentlyAvailable(context)
        if (cm == null) {
            onDispose { }
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isDeviceOnline = true
                }

                override fun onLost(network: Network) {
                    isDeviceOnline = isNetworkCurrentlyAvailable(context)
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    isDeviceOnline = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            }
            val registered = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    cm.registerDefaultNetworkCallback(callback)
                } else {
                    val req = NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()
                    cm.registerNetworkCallback(req, callback)
                }
                true
            }.getOrDefault(false)

            onDispose {
                if (registered) {
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        }
    }

    LaunchedEffect(isPortalVisible) {
        webView.visibility = if (isPortalVisible) View.VISIBLE else View.GONE
        popupWebView?.visibility = if (isPortalVisible) View.VISIBLE else View.GONE
        if (isPortalVisible) {
            webView.onResume()
            popupWebView?.onResume()
            webView.resumeTimers()
            canGoBack = webView.canGoBack()
        } else {
            webView.onPause()
            popupWebView?.onPause()
        }
    }

    LaunchedEffect(desktopViewport) {
        val changed = webView.settings.useWideViewPort != desktopViewport
        webView.settings.apply {
            useWideViewPort = desktopViewport
            loadWithOverviewMode = desktopViewport
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                isAlgorithmicDarkeningAllowed = false
            }
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = WebSettings.getDefaultUserAgent(context)
        }
        if (changed && webView.url != null) {
            showBrandedLoading = true
            runCatching { CookieManager.getInstance().flush() }
            webView.reload()
        }
    }

    LaunchedEffect(viewAttached, portalCommand.requestId) {
        if (!viewAttached) return@LaunchedEffect
        if (portalCommand.requestId != lastLoadedRequestId || webView.url == null) {
            onMarkRequestHandled(portalCommand.requestId)
            closePopup()
            hasLoadError = false
            loadErrorDetail = null
            isLoading = true
            loadProgress = 10
            showBrandedLoading = true
            isDeviceOnline = isNetworkCurrentlyAvailable(context)
            webView.post {
                val safeUrl = PortalUrlPolicy.validatePortalUrl(portalCommand.url)
                if (safeUrl != null) {
                    blockedDestination = null
                    webView.loadUrl(safeUrl)
                } else {
                    isLoading = false
                    showBrandedLoading = false
                    blockedDestination = portalCommand.url to "Blocked unsafe or non-HTTPS portal destination."
                }
            }
        }
    }

    DisposableEffect(webView, portalCommand.section) {
        webView.setBackgroundColor(AndroidColor.WHITE)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }
        fun handlePortalUrl(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            val rawUrl = uri.toString()
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = PortalUrlPolicy.normalizeHost(uri.host)

            if (rawUrl == "about:blank") {
                return false
            }

            // Reject non-HTTPS schemes for main/popup navigation (no http downgrade, javascript:, file:, content:, intent:)
            if (scheme == "http") {
                blockedDestination = PortalUrlPolicy.redactUrlForLog(rawUrl) to
                    "Blocked insecure HTTP navigation. Only HTTPS access to the official portal is allowed."
                return true
            }
            if (scheme != "https") {
                blockedDestination = (scheme.ifBlank { "unknown" } + "://") to
                    "Blocked unsupported navigation scheme for your security."
                return true
            }

            if (PortalUrlPolicy.isAllowedPortalUrl(rawUrl)) {
                blockedDestination = null
                return false
            }

            if (PortalUrlPolicy.isLookalikeGovernmentHost(host)) {
                blockedDestination = PortalUrlPolicy.redactUrlForLog(rawUrl) to
                    "Blocked lookalike or unapproved government-style host."
                return true
            }

            if (PortalUrlPolicy.isSafeExternalUrl(rawUrl)) {
                onOpenExternal(rawUrl)
                return true
            }

            blockedDestination = PortalUrlPolicy.redactUrlForLog(rawUrl) to
                "Blocked unsafe or malformed external destination."
            return true
        }

        fun handlePortalDownload(
            url: String,
            userAgent: String,
            contentDisposition: String?,
            mimeType: String?
        ) {
            val safeUrl = PortalUrlPolicy.validatePortalUrl(url)
            if (safeUrl == null) {
                blockedDestination = PortalUrlPolicy.redactUrlForLog(url) to
                    "Blocked download from an unapproved or non-HTTPS source."
                return
            }
            onPortalDownload(safeUrl, userAgent, contentDisposition, mimeType, portalCommand.section)
        }

        fun createPopupWebView(): WebView {
            // Destroy any existing popup before creating a new one
            popupWebView?.let { old ->
                runCatching {
                    old.stopLoading()
                    (old.parent as? ViewGroup)?.removeView(old)
                    old.destroy()
                }
            }
            return WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(AndroidColor.WHITE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                }
                val popupRef = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(popupRef, false)
                }
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    setSupportMultipleWindows(true)
                    domStorageEnabled = true
                    databaseEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    @Suppress("DEPRECATION")
                    saveFormData = false
                    builtInZoomControls = true
                    displayZoomControls = false
                    setSupportZoom(true)
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    // Wide desktop-fit viewport so wide Nakal (Form No. 10) tables fit & zoom smoothly
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        safeBrowsingEnabled = true
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        isAlgorithmicDarkeningAllowed = false
                    }
                    userAgentString = WebSettings.getDefaultUserAgent(context)
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        return handlePortalUrl(view, request)
                    }

                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        popupLoading = true
                        if (!url.isNullOrBlank() && url != "about:blank") {
                            popupUrl = url
                        }
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        popupLoading = false
                        popupProgress = 100
                        if (!url.isNullOrBlank() && url != "about:blank") {
                            popupUrl = url
                        }
                        popupTitle = view.title?.takeIf { it.isNotBlank() && it != "about:blank" } ?: "Nakal Report"
                        installPortalSelectPicker(view, url ?: view.url)
                        runCatching { CookieManager.getInstance().flush() }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        handler?.cancel()
                        popupLoading = false
                        blockedDestination = PortalUrlPolicy.redactUrlForLog(error?.url ?: popupUrl) to
                            "TLS certificate verification failed (code ${error?.primaryError ?: -1}). Connection cancelled for your security."
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        popupProgress = newProgress
                        popupLoading = newProgress < 100
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank() && title != "about:blank") {
                            popupTitle = title
                        }
                    }

                    override fun onCloseWindow(window: WebView?) {
                        closePopup()
                    }

                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?
                    ): Boolean {
                        // Reuse the popup WebView for nested target="_blank" links
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        transport.webView = popupRef
                        resultMsg.sendToTarget()
                        return true
                    }

                    override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                        if (result == null) return false
                        activeJsDialog = PortalJsDialog.Alert(message.orEmpty(), result)
                        return true
                    }

                    override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                        if (result == null) return false
                        activeJsDialog = PortalJsDialog.Confirm(message.orEmpty(), result)
                        return true
                    }

                    override fun onJsPrompt(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        defaultValue: String?,
                        result: JsPromptResult?
                    ): Boolean {
                        if (result == null) return false
                        activeJsDialog = PortalJsDialog.Prompt(message.orEmpty(), defaultValue.orEmpty(), result)
                        return true
                    }
                }
                setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                    handlePortalDownload(url, userAgent, contentDisposition, mimetype)
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return handlePortalUrl(view, request)
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                hasLoadError = false
                loadErrorDetail = null
                isLoading = true
                if (!url.isNullOrBlank()) currentUrl = url
                canGoBack = view.canGoBack()
            }

            override fun onPageCommitVisible(view: WebView, url: String?) {
                super.onPageCommitVisible(view, url)
                if (!hasLoadError) {
                    showBrandedLoading = false
                }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                isLoading = false
                loadProgress = 100
                showBrandedLoading = false
                if (!hasLoadError) {
                    hasSuccessfulLoad = true
                }
                if (!url.isNullOrBlank()) currentUrl = url
                pageTitle = view.title?.takeIf { it.isNotBlank() } ?: "Jamabandi Haryana"
                canGoBack = view.canGoBack()
                installPortalSelectPicker(view, url ?: view.url)
                runCatching { CookieManager.getInstance().flush() }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    isLoading = false
                    showBrandedLoading = false
                    hasLoadError = true
                    loadErrorDetail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        error.description?.toString()?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    isDeviceOnline = isNetworkCurrentlyAvailable(context)
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                    isLoading = false
                    showBrandedLoading = false
                    hasLoadError = true
                    loadErrorDetail = "Portal returned HTTP ${errorResponse.statusCode}."
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                // Never bypass TLS certificate verification.
                handler?.cancel()
                isLoading = false
                showBrandedLoading = false
                hasLoadError = true
                loadErrorDetail = "TLS certificate verification failed (code ${error?.primaryError ?: -1}). Connection cancelled for your security."
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadProgress = newProgress
                isLoading = newProgress < 100
                if (newProgress >= 80) {
                    showBrandedLoading = false
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val newPopup = createPopupWebView()
                popupUrl = ""
                popupTitle = "Nakal Report"
                popupProgress = 10
                popupLoading = true
                popupWebView = newPopup
                transport.webView = newPopup
                resultMsg.sendToTarget()
                return true
            }

            override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                if (result == null) return false
                activeJsDialog = PortalJsDialog.Alert(message.orEmpty(), result)
                return true
            }

            override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                if (result == null) return false
                activeJsDialog = PortalJsDialog.Confirm(message.orEmpty(), result)
                return true
            }

            override fun onJsPrompt(
                view: WebView?,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult?
            ): Boolean {
                if (result == null) return false
                activeJsDialog = PortalJsDialog.Prompt(message.orEmpty(), defaultValue.orEmpty(), result)
                return true
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            handlePortalDownload(url, userAgent, contentDisposition, mimetype)
        }

        onDispose {
            // Lifecycle cleanup handled at JamabandiApp level for single persistent WebView
        }
    }

    val showOfflineOrErrorOverlay = hasLoadError || (!isDeviceOnline && !hasSuccessfulLoad && !isLoading)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .imePadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
                if (isLoading && !showOfflineOrErrorOverlay && !showBrandedLoading) {
                    LinearProgressIndicator(
                        progress = { (loadProgress / 100f).coerceIn(0.06f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .testTag("portal_loading_indicator"),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { ctx ->
                            PullToRefreshWebViewHost(ctx).apply {
                                attachWebView(webView)
                                viewAttached = true
                            }
                        },
                        update = { host ->
                            host.attachWebView(webView)
                            host.pullEnabled = isPortalVisible && popupWebView == null
                            webView.visibility = if (isPortalVisible) View.VISIBLE else View.GONE
                            host.onPullChanged = { progress ->
                                mainPullProgress = progress
                            }
                            host.onRefreshTriggered = {
                                isDeviceOnline = isNetworkCurrentlyAvailable(context)
                                hasLoadError = false
                                loadErrorDetail = null
                                isLoading = true
                                loadProgress = 10
                                showBrandedLoading = true
                                runCatching { CookieManager.getInstance().flush() }
                                val target = PortalUrlPolicy.validatePortalUrl(currentUrl)
                                    ?: PortalUrlPolicy.validatePortalUrl(portalCommand.url)
                                    ?: PortalSection.PORTAL_HOME_URL
                                if (webView.url.isNullOrBlank()) {
                                    webView.loadUrl(target)
                                } else {
                                    webView.reload()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("portal_webview")
                    )

                    PullToRefreshBadge(
                        progress = mainPullProgress,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .testTag("portal_pull_to_refresh_indicator")
                    )

                    // Branded Loading / Reloading Card Overlay while navigating/reloading
                    PortalBrandedLoadingHost(
                        visible = showBrandedLoading && !showOfflineOrErrorOverlay && isDeviceOnline,
                        title = strings.loadingScreenTitle,
                        subtitle = strings.loadingScreenSubtitle,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (showOfflineOrErrorOverlay) {
                        val offline = !isDeviceOnline
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("portal_offline_state"),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (offline) Icons.Filled.WifiOff else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (offline) strings.portalOfflineNetworkTitle else strings.portalOfflineTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (offline) {
                                        strings.portalOfflineNetworkBody
                                    } else {
                                        buildString {
                                            append(strings.portalOfflineBody)
                                            if (!loadErrorDetail.isNullOrBlank()) {
                                                append("\n\n")
                                                append(loadErrorDetail)
                                            }
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(22.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = {
                                            isDeviceOnline = isNetworkCurrentlyAvailable(context)
                                            hasLoadError = false
                                            loadErrorDetail = null
                                            isLoading = true
                                            showBrandedLoading = true
                                            val target = PortalUrlPolicy.validatePortalUrl(currentUrl)
                                                ?: PortalUrlPolicy.validatePortalUrl(portalCommand.url)
                                                ?: PortalSection.PORTAL_HOME_URL
                                            blockedDestination = null
                                            webView.loadUrl(target)
                                        },
                                        modifier = Modifier.testTag("portal_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(strings.retryConnection)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenExternal(currentUrl.ifBlank { portalCommand.url }) },
                                        modifier = Modifier.testTag("portal_open_external_fallback")
                                    ) {
                                        Text(strings.portalOpenExternal)
                                    }
                                }
                            }
                        }
                    }

                    // Popup window viewer (e.g. Jamabandi Nakal Form No. 10 / target="_blank" / window.open)
                    popupWebView?.let { activePopup ->
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("portal_popup_overlay"),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = closePopup,
                                            modifier = Modifier.testTag("portal_popup_close_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = strings.cancelLabel,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = popupTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (popupUrl.isNotBlank()) {
                                                Text(
                                                    text = popupUrl,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                onDownloadNakalPdf(
                                                    activePopup,
                                                    popupTitle.ifBlank { "Jamabandi Nakal" },
                                                    popupUrl.ifBlank { activePopup.url.orEmpty() }
                                                )
                                            },
                                            enabled = !isCapturingPdf && !popupLoading,
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                                horizontal = 10.dp,
                                                vertical = 6.dp
                                            ),
                                            modifier = Modifier
                                                .height(34.dp)
                                                .testTag("portal_popup_download_pdf_button")
                                        ) {
                                            if (isCapturingPdf) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Download,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isCapturingPdf) "Saving..." else "PDF",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                        if (PortalUrlPolicy.isAllowedPortalUrl(popupUrl)) {
                                            IconButton(
                                                onClick = { onOpenExternal(popupUrl) },
                                                modifier = Modifier.testTag("portal_popup_open_external")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = strings.portalOpenExternal,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                                if (popupLoading) {
                                    LinearProgressIndicator(
                                        progress = { (popupProgress / 100f).coerceIn(0.06f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.5.dp),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        trackColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            PullToRefreshWebViewHost(ctx).apply {
                                                attachWebView(activePopup)
                                            }
                                        },
                                        update = { host ->
                                            host.attachWebView(activePopup)
                                            host.pullEnabled = isPortalVisible
                                            activePopup.visibility = if (isPortalVisible) View.VISIBLE else View.GONE
                                            host.onPullChanged = { progress ->
                                                popupPullProgress = progress
                                            }
                                            host.onRefreshTriggered = {
                                                popupLoading = true
                                                popupProgress = 10
                                                runCatching { CookieManager.getInstance().flush() }
                                                if (activePopup.url.isNullOrBlank() && PortalUrlPolicy.isAllowedPortalUrl(popupUrl)) {
                                                    activePopup.loadUrl(popupUrl)
                                                } else {
                                                    activePopup.reload()
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("portal_popup_webview")
                                    )

                                    PullToRefreshBadge(
                                        progress = popupPullProgress,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .testTag("portal_popup_pull_to_refresh_indicator")
                                    )
                                }
                            }
                        }
                    }
                    // Explicit banner when an unsafe, non-HTTPS, or lookalike destination is blocked
                    blockedDestination?.let { (blockedUrl, reason) ->
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(12.dp)
                                .testTag("portal_blocked_destination_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Navigation Blocked",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = reason + if (blockedUrl.isNotBlank()) "\n$blockedUrl" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            blockedDestination = null
                                            closePopup()
                                            val safeHome = PortalUrlPolicy.validatePortalUrl(portalCommand.url)
                                                ?: PortalSection.PORTAL_HOME_URL
                                            webView.loadUrl(safeHome)
                                        }
                                    ) {
                                        Text(strings.navPortal)
                                    }
                                    OutlinedButton(onClick = { blockedDestination = null }) {
                                        Text(strings.cancelLabel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

        // Native Material dialogs for jamabandi.nic.in JS alerts/confirms/prompts (e.g. Invalid Captcha)
        activeJsDialog?.let { dlg ->
            when (dlg) {
                is PortalJsDialog.Alert -> {
                    AlertDialog(
                        onDismissRequest = {
                            runCatching { dlg.result.confirm() }
                            activeJsDialog = null
                        },
                        title = { Text(strings.headerTitle) },
                        text = { Text(dlg.message) },
                        confirmButton = {
                            Button(onClick = {
                                runCatching { dlg.result.confirm() }
                                activeJsDialog = null
                            }) {
                                Text("OK")
                            }
                        }
                    )
                }
                is PortalJsDialog.Confirm -> {
                    AlertDialog(
                        onDismissRequest = {
                            runCatching { dlg.result.cancel() }
                            activeJsDialog = null
                        },
                        title = { Text(strings.headerTitle) },
                        text = { Text(dlg.message) },
                        confirmButton = {
                            Button(onClick = {
                                runCatching { dlg.result.confirm() }
                                activeJsDialog = null
                            }) {
                                Text("OK")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                runCatching { dlg.result.cancel() }
                                activeJsDialog = null
                            }) {
                                Text(strings.cancelLabel)
                            }
                        }
                    )
                }
                is PortalJsDialog.Prompt -> {
                    var promptValue by remember(dlg) { mutableStateOf(dlg.defaultValue) }
                    AlertDialog(
                        onDismissRequest = {
                            runCatching { dlg.result.cancel() }
                            activeJsDialog = null
                        },
                        title = { Text(strings.headerTitle) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (dlg.message.isNotBlank()) Text(dlg.message)
                                OutlinedTextField(
                                    value = promptValue,
                                    onValueChange = { promptValue = it },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                runCatching { dlg.result.confirm(promptValue) }
                                activeJsDialog = null
                            }) {
                                Text("OK")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                runCatching { dlg.result.cancel() }
                                activeJsDialog = null
                            }) {
                                Text(strings.cancelLabel)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PortalBrandedLoadingHost(
    visible: Boolean,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(160)),
        exit = fadeOut(animationSpec = tween(240))
    ) {
        PortalLoadingOverlay(
            title = title,
            subtitle = subtitle,
            modifier = Modifier
                .fillMaxSize()
                .testTag("portal_branded_loading_overlay")
        )
    }
}

@Composable
private fun PortalLoadingOverlay(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "portal_loading_spinner")
    val spinnerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_rotation"
    )

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFE5F3FF),
                    Color(0xFFFFFFFF),
                    Color(0xFFF3F9FF),
                    Color(0xFFDCF0FF)
                )
            )
        )
    ) {
        // Soft top & bottom wave ribbons + subtle civic skyline horizon artwork
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft upper wave accent
            val topWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.14f)
                cubicTo(w * 0.72f, h * 0.22f, w * 0.35f, h * 0.05f, 0f, h * 0.18f)
                close()
            }
            drawPath(
                path = topWave,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF8FD5FF).copy(alpha = 0.28f),
                        Color(0xFF12D8E8).copy(alpha = 0.14f)
                    )
                )
            )

            // Back bottom wave
            val backWave = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.78f)
                cubicTo(w * 0.28f, h * 0.70f, w * 0.65f, h * 0.88f, w, h * 0.75f)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = backWave,
                color = Color(0xFF6BC4FF).copy(alpha = 0.28f)
            )

            // Front civic skyline / layered architectural horizon silhouette
            val skylineBaseY = h * 0.90f
            val skyline = Path().apply {
                moveTo(0f, h)
                lineTo(0f, skylineBaseY)
                lineTo(w * 0.08f, skylineBaseY)
                lineTo(w * 0.08f, skylineBaseY - h * 0.045f)
                lineTo(w * 0.17f, skylineBaseY - h * 0.045f)
                lineTo(w * 0.17f, skylineBaseY - h * 0.02f)
                lineTo(w * 0.24f, skylineBaseY - h * 0.06f)
                lineTo(w * 0.33f, skylineBaseY - h * 0.06f)
                lineTo(w * 0.33f, skylineBaseY - h * 0.03f)
                lineTo(w * 0.44f, skylineBaseY - h * 0.055f)
                lineTo(w * 0.56f, skylineBaseY - h * 0.055f)
                lineTo(w * 0.56f, skylineBaseY - h * 0.02f)
                lineTo(w * 0.62f, skylineBaseY - h * 0.095f)
                lineTo(w * 0.68f, skylineBaseY - h * 0.095f)
                lineTo(w * 0.68f, skylineBaseY - h * 0.025f)
                lineTo(w * 0.76f, skylineBaseY - h * 0.06f)
                lineTo(w * 0.86f, skylineBaseY - h * 0.06f)
                lineTo(w * 0.86f, skylineBaseY - h * 0.03f)
                lineTo(w * 0.94f, skylineBaseY - h * 0.045f)
                lineTo(w, skylineBaseY - h * 0.02f)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = skyline,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A66C2).copy(alpha = 0.78f),
                        Color(0xFF063B83).copy(alpha = 0.92f)
                    ),
                    startY = skylineBaseY - h * 0.10f,
                    endY = h
                )
            )

            // Crisp turquoise water ribbon along very bottom
            val ribbon = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.93f)
                cubicTo(w * 0.35f, h * 0.89f, w * 0.70f, h * 0.96f, w, h * 0.91f)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = ribbon,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF12D8E8).copy(alpha = 0.75f),
                        Color(0xFF0877D1).copy(alpha = 0.80f),
                        Color(0xFF12D8E8).copy(alpha = 0.75f)
                    )
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Civic Emblem Seal
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0856B8), Color(0xFF062559))
                        )
                    )
                    .border(2.dp, Color(0xFF12D8E8).copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalance,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(42.dp)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF061D45),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Thin divider with centered diamond accent
            Row(
                modifier = Modifier.fillMaxWidth(0.72f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Color(0xFF0877D1).copy(alpha = 0.45f))
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .rotate(45f)
                        .background(Color(0xFF063B83))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Color(0xFF0877D1).copy(alpha = 0.45f))
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                color = Color(0xFF1C3557),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Smooth Cyan-to-Royal-Blue Rotating Ring Spinner
            Canvas(modifier = Modifier.size(56.dp)) {
                val strokeWidth = 5.5.dp.toPx()
                drawCircle(
                    color = Color(0xFFD5E9FA),
                    style = Stroke(width = strokeWidth)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0x0012D8E8),
                            Color(0xFF12D8E8),
                            Color(0xFF0877D1),
                            Color(0xFF063B83)
                        ),
                        center = Offset(size.width / 2f, size.height / 2f)
                    ),
                    startAngle = spinnerAngle,
                    sweepAngle = 275f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

private fun isNetworkCurrentlyAvailable(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
    } else {
        @Suppress("DEPRECATION")
        return cm.activeNetworkInfo?.isConnected == true
    }
}

internal fun refreshWebViewCaptcha(webView: WebView) {
    val script = """
        (function() {
            var inputs = document.querySelectorAll("input[type='text'], input:not([type])");
            for (var j = 0; j < inputs.length; j++) {
                var inp = inputs[j];
                var imeta = ((inp.id || '') + ' ' + (inp.name || '') + ' ' + (inp.placeholder || '')).toLowerCase();
                if (imeta.indexOf('captcha') !== -1 || imeta.indexOf('txtcode') !== -1 || imeta.indexOf('verif') !== -1) {
                    inp.value = '';
                }
            }
            var refreshBtn = document.querySelector("input[id*='refresh' i], input[name*='refresh' i], img[id*='refresh' i], img[alt*='refresh' i], a[id*='refresh' i], button[id*='refresh' i], a[onclick*='captcha' i], img[onclick*='captcha' i]");
            if (refreshBtn) {
                try { refreshBtn.click(); } catch (e) {}
                return;
            }
            var imgs = document.querySelectorAll("img");
            for (var i = 0; i < imgs.length; i++) {
                var img = imgs[i];
                var meta = ((img.id || '') + ' ' + (img.src || '') + ' ' + (img.alt || '') + ' ' + (img.className || '')).toLowerCase();
                if (meta.indexOf('refresh') !== -1 || meta.indexOf('reload') !== -1 || meta.indexOf('logo') !== -1) {
                    continue;
                }
                if (meta.indexOf('captcha') !== -1 || meta.indexOf('cimage') !== -1 || meta.indexOf('verify') !== -1 || meta.indexOf('secimg') !== -1 || meta.indexOf('capimg') !== -1 || meta.indexOf('.ashx') !== -1) {
                    if (img.src && img.src.indexOf('http') === 0) {
                        try {
                            var u = new URL(img.src);
                            u.searchParams.delete('_tok');
                            u.searchParams.set('_t', String(Date.now()));
                            img.src = u.toString();
                        } catch (err) {
                            var sep = img.src.indexOf('?') !== -1 ? '&' : '?';
                            img.src = img.src + sep + '_t=' + Date.now();
                        }
                    }
                }
            }
        })();
    """.trimIndent()
    webView.post {
        webView.evaluateJavascript(script, null)
    }
}

@Composable
fun SavePortalPdfDialog(
    strings: AppStrings,
    defaultTitle: String,
    defaultType: RecordType,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        type: RecordType,
        district: String,
        tehsil: String,
        village: String,
        khewat: String,
        khasra: String,
        owner: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(defaultTitle) }
    var selectedType by remember { mutableStateOf(defaultType) }
    var district by remember { mutableStateOf("") }
    var tehsil by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var khewat by remember { mutableStateOf("") }
    var khasra by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.captureDialogTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.captureDialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.recordTitleLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_title_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        RecordType.NAKAL to strings.filterNakal,
                        RecordType.MUTATION to strings.filterMutation,
                        RecordType.MAP to strings.filterMap,
                        RecordType.DEED to strings.filterDeed
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(strings.districtLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tehsil,
                        onValueChange = { tehsil = it },
                        label = { Text(strings.tehsilLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = village,
                    onValueChange = { village = it },
                    label = { Text(strings.villageLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = khewat,
                        onValueChange = { khewat = it },
                        label = { Text(strings.khewatLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = khasra,
                        onValueChange = { khasra = it },
                        label = { Text(strings.khasraLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text(strings.ownerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, selectedType, district, tehsil, village, khewat, khasra, owner)
                },
                modifier = Modifier.testTag("confirm_save_pdf_button")
            ) {
                Text(strings.saveRecordConfirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
        }
    )
}

object PortalPullToRefreshMath {
    const val TRIGGER_DISTANCE_DP = 104f
    const val MAX_VISUAL_DISTANCE_DP = 144f
    private const val DRAG_RESISTANCE = 0.55f

    fun shouldBeginPull(
        canScrollUp: Boolean,
        pointerCount: Int,
        dx: Float,
        dy: Float,
        touchSlop: Float
    ): Boolean {
        if (canScrollUp || pointerCount != 1) return false
        return dy > touchSlop * 2f && dy > abs(dx) * 1.6f
    }

    fun computeDampedOffset(rawDy: Float, triggerPx: Float, maxPx: Float): Float {
        if (rawDy <= 0f || maxPx <= 0f) return 0f
        val linear = rawDy * DRAG_RESISTANCE
        return if (linear <= triggerPx) {
            linear
        } else {
            val extra = linear - triggerPx
            val headroom = (maxPx - triggerPx).coerceAtLeast(1f)
            (triggerPx + headroom * (extra / (extra + headroom))).coerceAtMost(maxPx)
        }
    }

    fun computeProgress(dampedOffset: Float, triggerPx: Float): Float {
        if (triggerPx <= 0f || dampedOffset <= 0f) return 0f
        return (dampedOffset / triggerPx).coerceIn(0f, 1f)
    }

    fun shouldTriggerReload(dampedOffset: Float, triggerPx: Float): Boolean {
        return triggerPx > 0f && dampedOffset >= triggerPx
    }
}

private class PullToRefreshWebViewHost(context: Context) : FrameLayout(context) {
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val triggerPx = PortalPullToRefreshMath.TRIGGER_DISTANCE_DP * density
    private val maxPx = PortalPullToRefreshMath.MAX_VISUAL_DISTANCE_DP * density

    private var webViewRef: WebView? = null
    private var startX = 0f
    private var startY = 0f
    private var pullOriginY = 0f
    private var currentOffsetPx = 0f
    private var isPulling = false
    private var cancelledForGesture = false
    private var crossedThreshold = false

    var pullEnabled: Boolean = true
    var onPullChanged: ((Float) -> Unit)? = null
    var onRefreshTriggered: (() -> Unit)? = null

    fun attachWebView(wv: WebView) {
        if (webViewRef === wv && wv.parent === this) return
        (wv.parent as? ViewGroup)?.removeView(wv)
        removeAllViews()
        webViewRef = wv
        addView(
            wv,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    private fun childCanScrollUp(): Boolean {
        val wv = webViewRef ?: return true
        return wv.scrollY > 0 || wv.canScrollVertically(-1)
    }

    private fun resetPull() {
        val hadOffset = currentOffsetPx > 0f || isPulling
        isPulling = false
        crossedThreshold = false
        currentOffsetPx = 0f
        parent?.requestDisallowInterceptTouchEvent(false)
        if (hadOffset) {
            onPullChanged?.invoke(0f)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!pullEnabled || webViewRef == null) {
            resetPull()
            return false
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetPull()
                startX = ev.x
                startY = ev.y
                cancelledForGesture = childCanScrollUp()
                return false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.pointerCount > 1) {
                    cancelledForGesture = true
                    resetPull()
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (ev.pointerCount > 1) {
                    cancelledForGesture = true
                    resetPull()
                    return false
                }
                if (isPulling) return true
                if (cancelledForGesture) return false
                val dx = ev.x - startX
                val dy = ev.y - startY
                if (childCanScrollUp() || dy < -touchSlop || (abs(dx) > touchSlop && abs(dx) > abs(dy))) {
                    cancelledForGesture = true
                    return false
                }
                if (PortalPullToRefreshMath.shouldBeginPull(childCanScrollUp(), ev.pointerCount, dx, dy, touchSlop)) {
                    isPulling = true
                    pullOriginY = ev.y
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                return false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                resetPull()
                return false
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isPulling) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.pointerCount > 1) {
                    cancelledForGesture = true
                    resetPull()
                    return false
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val rawDy = (ev.y - pullOriginY).coerceAtLeast(0f)
                currentOffsetPx = PortalPullToRefreshMath.computeDampedOffset(rawDy, triggerPx, maxPx)
                val progress = PortalPullToRefreshMath.computeProgress(currentOffsetPx, triggerPx)
                val armed = PortalPullToRefreshMath.shouldTriggerReload(currentOffsetPx, triggerPx)
                if (armed && !crossedThreshold) {
                    crossedThreshold = true
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else if (!armed && crossedThreshold) {
                    crossedThreshold = false
                }
                onPullChanged?.invoke(progress)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val shouldReload = PortalPullToRefreshMath.shouldTriggerReload(currentOffsetPx, triggerPx)
                resetPull()
                if (shouldReload) {
                    val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        HapticFeedbackConstants.CONTEXT_CLICK
                    } else {
                        HapticFeedbackConstants.CLOCK_TICK
                    }
                    performHapticFeedback(haptic)
                    onRefreshTriggered?.invoke()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                resetPull()
                return true
            }
        }
        return true
    }
}

@Composable
private fun PullToRefreshBadge(
    progress: Float,
    modifier: Modifier = Modifier
) {
    if (progress <= 0.02f) return
    val armed = progress >= 1f
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 60),
        label = "ptr_progress"
    )
    val density = LocalDensity.current
    val maxDropPx = with(density) { 64.dp.toPx() }
    val startOffsetPx = with(density) { (-48).dp.toPx() }

    Surface(
        modifier = modifier
            .graphicsLayer {
                translationY = startOffsetPx + (maxDropPx - startOffsetPx) * animatedProgress
                val scale = 0.85f + 0.15f * animatedProgress
                scaleX = scale
                scaleY = scale
                alpha = animatedProgress.coerceIn(0.35f, 1f)
            }
            .size(44.dp),
        shape = CircleShape,
        color = if (armed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (armed) 1.5.dp else 1.dp,
            color = if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        shadowElevation = 6.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.size(34.dp),
                strokeWidth = 2.5.dp,
                color = if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(animatedProgress * 300f)
            )
        }
    }
}
