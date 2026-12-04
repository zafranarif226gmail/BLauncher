// All payloads are already password-encrypted by the client. Never log tokens or bodies.
const base = Deno.env.get('SUPABASE_URL')!;
const service = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!;
const anon = Deno.env.get('SUPABASE_ANON_KEY')!;
const MAX = 8 * 1024 * 1024;
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: {'Content-Type':'application/json','Cache-Control':'no-store'} });
const configured = () => ['DROPBOX_APP_KEY','DROPBOX_APP_SECRET','DROPBOX_REFRESH_TOKEN'].every(k => !!Deno.env.get(k));
async function ownerToken(): Promise<string> {
  const body = new URLSearchParams({grant_type:'refresh_token',refresh_token:Deno.env.get('DROPBOX_REFRESH_TOKEN')!,
    client_id:Deno.env.get('DROPBOX_APP_KEY')!,client_secret:Deno.env.get('DROPBOX_APP_SECRET')!});
  const r = await fetch('https://api.dropboxapi.com/oauth2/token',{method:'POST',body});
  if (!r.ok) throw new Error('Publisher Dropbox authorization unavailable');
  const data = await r.json();
  return data.access_token;
}
Deno.serve(async req => {
  try {
    const authorization = req.headers.get('Authorization');
    if (!authorization?.startsWith('Bearer ')) return json({error:'Authentication required'},401);
    const auth = await fetch(base+'/auth/v1/user',{headers:{Authorization:authorization,apikey:anon}});
    if (!auth.ok) return json({error:'Invalid authentication'},401);
    const user = await auth.json();
    const u = new URL(req.url), action = u.searchParams.get('action');
    if (action === 'status') return json({configured:configured()});
    if (!configured()) return json({error:'Publisher Dropbox is not configured. Keep the local ZIP.'},503);
    const id = u.searchParams.get('id') || '';
    if (!/^[0-9a-f-]{36}$/i.test(id) || !/^[0-9a-f-]{36}$/i.test(user.id)) return json({error:'Invalid identifier'},400);
    const records = await fetch(base+`/rest/v1/launcher_backups?id=eq.${id}&user_id=eq.${user.id}&provider=eq.publisher_dropbox`,
      {headers:{apikey:service,Authorization:`Bearer ${service}`}});
    if (!records.ok) return json({error:'Metadata unavailable'},503);
    const rows = await records.json();
    if (rows.length !== 1) return json({error:'Backup not found'},404);
    const row = rows[0];
    const partText = u.searchParams.get('part') || '';
    if (action !== 'delete' && !/^[0-9]{1,5}$/.test(partText)) return json({error:'Invalid part'},400);
    const part = Number(partText);
    if (action !== 'delete' && (part < 0 || part >= row.parts)) return json({error:'Invalid part'},400);
    const folder = `/BLauncher-Backups/${user.id}/${id}`;
    const token = await ownerToken();
    const headers = {Authorization:`Bearer ${token}`};
    if (action === 'upload' && req.method === 'POST' && row.status === 'uploading') {
      const chunks: Uint8Array[] = []; let size = 0;
      if (!req.body) return json({error:'Missing payload'},400);
      const reader = req.body.getReader();
      while (true) { const {done,value} = await reader.read(); if (done) break; size += value.length;
        if (size > MAX) { await reader.cancel(); return json({error:'Part too large'},413); } chunks.push(value); }
      const expected = Math.min(MAX, row.size_bytes - part * MAX);
      if (size !== expected) return json({error:'Incorrect part size'},400);
      const body = new Uint8Array(size); let offset = 0; for (const c of chunks) {body.set(c,offset); offset+=c.length;}
      const r = await fetch('https://content.dropboxapi.com/2/files/upload',{method:'POST',headers:{...headers,
        'Content-Type':'application/octet-stream','Dropbox-API-Arg':JSON.stringify({path:`${folder}/${part}.part`,mode:'overwrite',autorename:false,mute:true})},body});
      if (!r.ok) { const text = await r.text(); return json({error:text.includes('insufficient_space')?'Dropbox quota reached':'Dropbox upload failed'},text.includes('insufficient_space')?507:502); }
      await r.body?.cancel(); return json({ok:true});
    }
    if (action === 'download' && req.method === 'GET' && row.status === 'ready') {
      const r = await fetch('https://content.dropboxapi.com/2/files/download',{method:'POST',headers:{...headers,
        'Dropbox-API-Arg':JSON.stringify({path:`${folder}/${part}.part`})}});
      if (!r.ok) {await r.body?.cancel(); return json({error:'Backup part unavailable'},502);}
      return new Response(r.body,{headers:{'Content-Type':'application/octet-stream','Cache-Control':'no-store'}});
    }
    if (action === 'delete' && req.method === 'POST') {
      const r = await fetch('https://api.dropboxapi.com/2/files/delete_v2',{method:'POST',headers:{...headers,'Content-Type':'application/json'},body:JSON.stringify({path:folder})});
      if (!r.ok) { const data=await r.text(); if (!data.includes('not_found')) return json({error:'Backup cleanup failed'},502); }
      else await r.body?.cancel();
      return json({ok:true});
    }
    return json({error:'Invalid operation'},400);
  } catch { return json({error:'Cloud backup unavailable; preserve the local ZIP.'},503); }
});
