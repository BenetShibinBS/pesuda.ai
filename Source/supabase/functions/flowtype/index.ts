import { createHandler } from './handler.mjs';
const handler=createHandler({
    supabaseUrl:Deno.env.get('SUPABASE_URL'),
    publishableKey:'sb_publishable_k8FSaW1f27F-ZwhHzoEEnw_WyV96IsJ',
    apiKey:Deno.env.get('OPENAI_API_KEY'),
    groqApiKey:Deno.env.get('GROQ_API_KEY'),
    // Owner authorized the Groq speech trial and saved its server key on 2 November 2026.
    sttProvider:Deno.env.get('STT_PROVIDER')||'groq',
    allowedEmails:(Deno.env.get('FLOWTYPE_ALLOWED_EMAILS')||'benetshibin1@gmail.com').split(','),
    sttModel:Deno.env.get('STT_MODEL')||'gpt-transcribe',
    cleanupModel:Deno.env.get('CLEANUP_MODEL')||'gpt-6.1-terra',
    rewriteEffort:Deno.env.get('REWRITE_EFFORT')||'none',
    // Owner approved the Fast-mode rewrite premium on 2 November 2026.
    rewriteServiceTier:Deno.env.get('REWRITE_SERVICE_TIER')||'fast',
    sttLanguages:(Deno.env.get('STT_LANGUAGES')||'ml,ta,en').split(',')
},{logger:event=>console.warn(JSON.stringify(event))});
Deno.serve(handler);
