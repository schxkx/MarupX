"""Parse a built .inu.js without evaluating it. Output experimental MarupX manifest."""
import argparse, json, re
from pathlib import Path
ROOT=Path(__file__).parent

def convert(src):
    src=src.removeprefix('\ufeff').replace('\r\n','\n')
    if len(src)>12000: raise ValueError('Source exceeds 12,000 characters')
    m=re.match(r'\A// ==InuPlugin==[^\S\n]*\n(.*?)^// ==/InuPlugin==[^\S\n]*\n',src,re.S|re.M)
    if not m: raise ValueError('Missing manifest')
    fields={}
    for line in m[1].splitlines():
        x=re.fullmatch(r'//\s*@([\w:-]+)\s+(.+?)\s*',line)
        if not x: raise ValueError('Invalid header line')
        k,v=x.groups();fields.setdefault(k,[]).append(v)
    for k in ('id','name','version','platform','plugin-api'):
        if len(fields.get(k,[]))>1: raise ValueError('Duplicate '+k)
    if fields.get('grant'): raise ValueError('Unsupported grants: '+', '.join(fields['grant']))
    if fields.get('plugin-api')!=['1'] or fields.get('platform')!=['android']: raise ValueError('Requires Android API 1')
    name=fields.get('name',[''])[0]; id=fields.get('id',[''])[0]
    if not name or len(name.encode('utf-16-le'))//2>80 or not re.fullmatch(r'[a-zA-Z0-9._-]{1,48}',id): raise ValueError('Explicit valid ID and name required')
    body=src[m.end():]
    if not body.strip(): raise ValueError('Empty script')
    # Diagnostic only. The sandbox exposes no host bridge.
    unsupported=re.findall(r'\binu\s*\.\s*(jvm|xposed|android|fs|canvas|invokeRpc|invokeRaw|account|accounts|registerMessageAction|registerChatAction|registerProfileAction)\b',body)
    if unsupported: raise ValueError('Unsupported APIs (requires manual port): '+', '.join(sorted(set(unsupported))))
    code=(ROOT/'adapter.js').read_text()+'\nreturn runInu(input,'+json.dumps(fields,ensure_ascii=True)+',function(inu,localStorage){\n'+body+'\n});'
    result={'api':1,'id':id,'name':name,'button':'Open plugin','action':'run_ui','text':code}
    raw=json.dumps(result,ensure_ascii=False)
    if len(code.encode('utf-16-le'))//2>24576 or len(raw.encode('utf-16-le'))//2>49152: raise ValueError('Manifest exceeds preview size limit')
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('source',type=Path);p.add_argument('-o','--output',type=Path);a=p.parse_args()
    try:
        src=a.source.read_text(encoding='utf-8-sig');out=json.dumps(convert(src),ensure_ascii=False,indent=2)+'\n'
        if a.output:a.output.write_text(out,encoding='utf-8')
        else:print(out,end='')
    except (ValueError,OSError) as e:p.exit(1,str(e)+'\n')
