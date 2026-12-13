select * from bo_community bc;

update bo_community bc set bo_shortname = replace(bo_shortname, '/', '-');
update bo_community bc set bo_shortname = replace(bo_shortname, ' ', '-');
